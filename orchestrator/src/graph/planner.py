"""Graph-based task planning and execution."""
import asyncio
import logging
import re
from typing import Any, Dict, List, Optional, Set
from enum import Enum
from pydantic import BaseModel
import networkx as nx

logger = logging.getLogger(__name__)


class TaskStatus(str, Enum):
    """Status of a task."""
    PENDING = "pending"
    RUNNING = "running"
    COMPLETED = "completed"
    FAILED = "failed"
    SKIPPED = "skipped"


class Task(BaseModel):
    """Represents a single task in the graph."""
    name: str
    agent: str
    tool: str
    params: Dict[str, Any]
    depends_on: List[str] = []
    retry_count: int = 3
    timeout: int = 30
    condition: Optional[str] = None  # Conditional execution
    status: TaskStatus = TaskStatus.PENDING
    result: Optional[Any] = None
    error: Optional[str] = None


class GraphExecutionResult(BaseModel):
    """Result of graph execution."""
    success: bool
    tasks: Dict[str, Task]
    final_state: Dict[str, Any]
    execution_time: float
    error: Optional[str] = None


class Graph:
    """Task execution graph with dependency management."""

    def __init__(self, state_manager=None, mcp_client=None):
        self.tasks: Dict[str, Task] = {}
        self.graph = nx.DiGraph()
        self.state_manager = state_manager
        self.mcp_client = mcp_client

    def add_task(self, task: Task) -> None:
        """Add a task to the graph."""
        if task.name in self.tasks:
            raise ValueError(f"Task {task.name} already exists")

        self.tasks[task.name] = task
        self.graph.add_node(task.name)

        # Add edges for dependencies
        for dep in task.depends_on:
            if dep not in self.tasks:
                logger.warning(f"Dependency {dep} not found for task {task.name}")
            self.graph.add_edge(dep, task.name)

        logger.info(f"Added task: {task.name}")

    def validate(self) -> bool:
        """Validate the graph for cycles and missing dependencies."""
        # Check for cycles
        if not nx.is_directed_acyclic_graph(self.graph):
            raise ValueError("Graph contains cycles")

        # Check for missing dependencies
        for task_name, task in self.tasks.items():
            for dep in task.depends_on:
                if dep not in self.tasks:
                    raise ValueError(f"Task {task_name} depends on non-existent task {dep}")

        return True

    def get_execution_order(self) -> List[List[str]]:
        """Get the execution order of tasks in levels (parallel batches)."""
        self.validate()

        levels = []
        executed = set()

        while len(executed) < len(self.tasks):
            # Find tasks that can be executed (all dependencies met)
            current_level = []
            for task_name, task in self.tasks.items():
                if task_name not in executed:
                    if all(dep in executed for dep in task.depends_on):
                        current_level.append(task_name)

            if not current_level:
                break

            levels.append(current_level)
            executed.update(current_level)

        return levels

    async def execute(self) -> GraphExecutionResult:
        """Execute the task graph."""
        import time
        start_time = time.time()

        logger.info("Starting graph execution")

        try:
            levels = self.get_execution_order()
            logger.info(f"Execution plan: {len(levels)} levels")

            for level_idx, level in enumerate(levels):
                logger.info(f"Executing level {level_idx + 1}/{len(levels)}: {level}")

                # Execute all tasks in this level in parallel
                tasks_coroutines = [
                    self._execute_task(task_name)
                    for task_name in level
                ]

                await asyncio.gather(*tasks_coroutines, return_exceptions=True)

            execution_time = time.time() - start_time

            # Check if all tasks completed successfully
            failed_tasks = [
                name for name, task in self.tasks.items()
                if task.status == TaskStatus.FAILED
            ]

            success = len(failed_tasks) == 0

            logger.info(f"Graph execution completed in {execution_time:.2f}s (success: {success})")

            return GraphExecutionResult(
                success=success,
                tasks=self.tasks,
                final_state=self.state_manager.get_all() if self.state_manager else {},
                execution_time=execution_time,
                error=f"Tasks failed: {failed_tasks}" if failed_tasks else None
            )

        except Exception as e:
            execution_time = time.time() - start_time
            logger.error(f"Graph execution failed: {e}")

            return GraphExecutionResult(
                success=False,
                tasks=self.tasks,
                final_state=self.state_manager.get_all() if self.state_manager else {},
                execution_time=execution_time,
                error=str(e)
            )

    async def _execute_task(self, task_name: str) -> None:
        """Execute a single task."""
        task = self.tasks[task_name]

        # Check if condition is met (if specified)
        if task.condition and not self._evaluate_condition(task.condition):
            task.status = TaskStatus.SKIPPED
            logger.info(f"Task {task_name} skipped (condition not met)")
            return

        task.status = TaskStatus.RUNNING
        logger.info(f"Executing task: {task_name}")

        # Resolve parameters with state interpolation
        resolved_params = self._resolve_params(task.params)

        # Execute with retry logic
        for attempt in range(task.retry_count):
            try:
                # Call the MCP tool
                result = await asyncio.wait_for(
                    self.mcp_client.call_tool(
                        task.agent,
                        task.tool,
                        resolved_params
                    ),
                    timeout=task.timeout
                )

                task.result = result
                task.status = TaskStatus.COMPLETED

                # Store result in state
                if self.state_manager:
                    self.state_manager.set(f"{task_name}.result", result, changed_by=task_name)

                logger.info(f"Task {task_name} completed successfully")
                return

            except Exception as e:
                logger.warning(f"Task {task_name} attempt {attempt + 1}/{task.retry_count} failed: {e}")

                if attempt == task.retry_count - 1:
                    task.status = TaskStatus.FAILED
                    task.error = str(e)
                    logger.error(f"Task {task_name} failed after {task.retry_count} attempts")
                else:
                    await asyncio.sleep(2 ** attempt)  # Exponential backoff

    def _resolve_params(self, params: Dict[str, Any]) -> Dict[str, Any]:
        """Resolve parameter values from state using ${key} syntax."""
        if not self.state_manager:
            return params

        resolved = {}

        for key, value in params.items():
            if isinstance(value, str) and value.startswith("${") and value.endswith("}"):
                # Extract the state key
                state_key = value[2:-1]
                resolved[key] = self.state_manager.get(state_key, value)
            elif isinstance(value, dict):
                resolved[key] = self._resolve_params(value)
            elif isinstance(value, list):
                resolved[key] = [
                    self._resolve_params(item) if isinstance(item, dict) else item
                    for item in value
                ]
            else:
                resolved[key] = value

        return resolved

    def _evaluate_condition(self, condition: str) -> bool:
        """Evaluate a simple condition using state."""
        if not self.state_manager:
            return True

        # Simple condition evaluation (e.g., "user.status == 'active'")
        # For production, use a safer evaluation method
        try:
            state = self.state_manager.get_all()
            # This is a simplified evaluation - in production use a safe evaluator
            return eval(condition, {"state": state, "__builtins__": {}})
        except Exception as e:
            logger.error(f"Failed to evaluate condition '{condition}': {e}")
            return False

    def visualize(self) -> str:
        """Generate a text representation of the graph."""
        lines = ["Task Graph:", ""]

        levels = self.get_execution_order()

        for level_idx, level in enumerate(levels):
            lines.append(f"Level {level_idx + 1}:")
            for task_name in level:
                task = self.tasks[task_name]
                status_symbol = {
                    TaskStatus.PENDING: "⏳",
                    TaskStatus.RUNNING: "▶️",
                    TaskStatus.COMPLETED: "✅",
                    TaskStatus.FAILED: "❌",
                    TaskStatus.SKIPPED: "⏭️"
                }.get(task.status, "❓")

                lines.append(f"  {status_symbol} {task_name} ({task.agent}.{task.tool})")

                if task.depends_on:
                    lines.append(f"      depends on: {', '.join(task.depends_on)}")

            lines.append("")

        return "\n".join(lines)

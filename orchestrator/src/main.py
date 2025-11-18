"""Main orchestrator application."""
import asyncio
import logging
from contextlib import asynccontextmanager
from typing import Any, Dict, List

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

from mcp import MCPClient
from state import StateManager
from graph import Graph, Task, TaskStatus

# Configure logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
logger = logging.getLogger(__name__)

# Global instances
mcp_client: MCPClient = None
state_manager: StateManager = None


@asynccontextmanager
async def lifespan(app: FastAPI):
    """Manage application lifespan."""
    global mcp_client, state_manager

    logger.info("Starting orchestrator...")

    # Initialize components
    mcp_client = MCPClient()
    state_manager = StateManager()

    # Register agents
    agents = [
        ("db-agent", "http://db-agent:8001"),
        ("cache-agent", "http://cache-agent:8002"),
        ("notification-agent", "http://notification-agent:8003"),
    ]

    for name, url in agents:
        try:
            await mcp_client.register_agent(name, url)
        except Exception as e:
            logger.warning(f"Failed to register {name}: {e}")

    logger.info("Orchestrator ready")

    yield

    # Cleanup
    await mcp_client.close()
    logger.info("Orchestrator shutdown")


app = FastAPI(
    title="Multi-Agent Orchestrator",
    description="Graph-based multi-agent orchestration framework",
    version="1.0.0",
    lifespan=lifespan
)


# Request/Response models
class TaskRequest(BaseModel):
    """Request to create a task."""
    name: str
    agent: str
    tool: str
    params: Dict[str, Any]
    depends_on: List[str] = []
    retry_count: int = 3
    timeout: int = 30
    condition: str = None


class GraphRequest(BaseModel):
    """Request to execute a graph."""
    tasks: List[TaskRequest]


class GraphResponse(BaseModel):
    """Response from graph execution."""
    success: bool
    execution_time: float
    tasks: Dict[str, Dict[str, Any]]
    final_state: Dict[str, Any]
    error: str = None


class ToolCallRequest(BaseModel):
    """Request to call a tool directly."""
    agent: str
    tool: str
    params: Dict[str, Any]


@app.get("/")
async def root():
    """Root endpoint."""
    return {
        "service": "multi-agent-orchestrator",
        "version": "1.0.0",
        "status": "running"
    }


@app.get("/health")
async def health():
    """Health check endpoint."""
    return {"status": "healthy"}


@app.get("/agents")
async def list_agents():
    """List all registered agents and their tools."""
    return {
        "agents": {
            name: {
                "url": agent.url,
                "tools": [{"name": t.name, "description": t.description} for t in agent.tools]
            }
            for name, agent in mcp_client.agents.items()
        }
    }


@app.post("/execute", response_model=GraphResponse)
async def execute_graph(request: GraphRequest):
    """Execute a task graph."""
    try:
        # Create graph
        graph = Graph(state_manager=state_manager, mcp_client=mcp_client)

        # Add tasks
        for task_req in request.tasks:
            task = Task(
                name=task_req.name,
                agent=task_req.agent,
                tool=task_req.tool,
                params=task_req.params,
                depends_on=task_req.depends_on,
                retry_count=task_req.retry_count,
                timeout=task_req.timeout,
                condition=task_req.condition
            )
            graph.add_task(task)

        # Execute
        result = await graph.execute()

        # Convert to response
        return GraphResponse(
            success=result.success,
            execution_time=result.execution_time,
            tasks={
                name: {
                    "status": task.status,
                    "result": task.result,
                    "error": task.error
                }
                for name, task in result.tasks.items()
            },
            final_state=result.final_state,
            error=result.error
        )

    except Exception as e:
        logger.error(f"Failed to execute graph: {e}")
        raise HTTPException(status_code=500, detail=str(e))


@app.post("/tools/call")
async def call_tool(request: ToolCallRequest):
    """Call a tool directly (bypass graph execution)."""
    try:
        result = await mcp_client.call_tool(
            request.agent,
            request.tool,
            request.params
        )
        return {"success": True, "result": result}
    except Exception as e:
        logger.error(f"Failed to call tool: {e}")
        raise HTTPException(status_code=500, detail=str(e))


@app.get("/state")
async def get_state():
    """Get current state."""
    return {
        "version": state_manager.version,
        "state": state_manager.get_all()
    }


@app.post("/state")
async def update_state(updates: Dict[str, Any]):
    """Update state."""
    version = state_manager.update(updates, changed_by="api")
    return {
        "version": version,
        "state": state_manager.get_all()
    }


@app.get("/state/history")
async def get_state_history(limit: int = 10):
    """Get state history."""
    history = state_manager.get_history(limit)
    return {
        "history": [
            {
                "version": h.version,
                "timestamp": h.timestamp.isoformat(),
                "changed_by": h.changed_by,
                "data": h.data
            }
            for h in history
        ]
    }


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)

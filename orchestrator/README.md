# Python Orchestrator

The orchestrator is the brain of the multi-agent framework. It manages task graphs, coordinates agent execution, and maintains shared state.

## Architecture

### Components

1. **Graph Planner** (`src/graph/planner.py`)
   - Defines task execution graphs
   - Manages dependencies and execution order
   - Supports parallel and sequential execution
   - Handles retry logic and error recovery

2. **MCP Client** (`src/mcp/client.py`)
   - Communicates with Kotlin agents via MCP protocol
   - Auto-discovers available tools
   - Manages agent registration

3. **State Manager** (`src/state/manager.py`)
   - Maintains shared state across tasks
   - Provides versioning and history
   - Supports rollback operations

## API Endpoints

### `GET /`
Root endpoint with service info.

### `GET /health`
Health check endpoint.

### `GET /agents`
List all registered agents and their tools.

**Response:**
```json
{
  "agents": {
    "db-agent": {
      "url": "http://db-agent:8001",
      "tools": [
        {"name": "query", "description": "Query database"},
        ...
      ]
    }
  }
}
```

### `POST /execute`
Execute a task graph.

**Request:**
```json
{
  "tasks": [
    {
      "name": "task1",
      "agent": "db-agent",
      "tool": "query",
      "params": {"table": "users"},
      "depends_on": [],
      "retry_count": 3,
      "timeout": 30
    }
  ]
}
```

**Response:**
```json
{
  "success": true,
  "execution_time": 1.23,
  "tasks": {
    "task1": {
      "status": "completed",
      "result": {...}
    }
  },
  "final_state": {...}
}
```

### `POST /tools/call`
Call a tool directly (bypass graph execution).

**Request:**
```json
{
  "agent": "db-agent",
  "tool": "query",
  "params": {"table": "users"}
}
```

### `GET /state`
Get current shared state.

### `POST /state`
Update shared state.

### `GET /state/history`
Get state change history.

## Task Graph Features

### Dependencies
Tasks can depend on other tasks:
```python
{
  "name": "task2",
  "depends_on": ["task1"]
}
```

### State Interpolation
Reference previous task results:
```python
{
  "params": {
    "value": "${task1.result}"
  }
}
```

### Conditional Execution
Execute tasks based on conditions:
```python
{
  "condition": "state['user.status'] == 'active'"
}
```

### Retry Logic
Automatic retry with exponential backoff:
```python
{
  "retry_count": 3,
  "timeout": 30
}
```

## Development

### Running Locally
```bash
cd orchestrator
pip install -r requirements.txt
python -m uvicorn src.main:app --reload
```

### Environment Variables
- `LOG_LEVEL`: Logging level (default: INFO)

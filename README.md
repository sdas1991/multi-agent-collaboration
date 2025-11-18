# Multi-Agent Collaboration Framework

A lightweight multi-agent orchestration framework inspired by CrewAI and LangGraph, built with Python and Kotlin.

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                  Python Orchestrator                     │
│              (Graph Planner & Executor)                  │
│                                                          │
│  • Task Graph Definition                                │
│  • Agent Coordination                                   │
│  • State Management                                     │
│  • Execution Flow Control                               │
└──────────────────┬──────────────────────────────────────┘
                   │
                   │ MCP Protocol (JSON-RPC over HTTP)
                   │
      ┌────────────┼────────────┬─────────────────┐
      │            │            │                 │
┌─────▼─────┐ ┌───▼──────┐ ┌───▼──────┐   ┌─────▼──────┐
│ DB Agent  │ │  Cache   │ │Notification│ │  Custom    │
│ (Kotlin)  │ │  Agent   │ │   Agent    │ │  Agents    │
│           │ │ (Kotlin) │ │  (Kotlin)  │ │  (Kotlin)  │
│ - Query   │ │ - Set    │ │ - Email    │ │ - ...      │
│ - Insert  │ │ - Get    │ │ - Slack    │ │            │
│ - Update  │ │ - Delete │ │ - SMS      │ │            │
└───────────┘ └──────────┘ └────────────┘ └────────────┘
```

## Key Features

### 1. **Graph-Based Orchestration**
- Define task execution graphs with dependencies
- Parallel and sequential execution support
- Dynamic routing based on conditions
- Error handling and retry logic

### 2. **MCP Communication Layer**
- Each Kotlin agent exposes tools via Model Context Protocol
- Standardized JSON-RPC interface
- Type-safe tool definitions
- Automatic tool discovery and registration

### 3. **Cross-Language State Management**
- Shared state accessible to all agents
- Immutable state updates
- State versioning and history

### 4. **Plug-in Architecture**
- Easy to add new agents
- Self-describing tools
- Zero-config deployment with Docker Compose

## Quick Start

```bash
# Start all services
docker compose up

# The orchestrator will be available at http://localhost:8000
# Individual agents run on ports 8001-8003
```

## Project Structure

```
.
├── orchestrator/          # Python orchestrator
│   ├── src/
│   │   ├── graph/        # Graph planning and execution
│   │   ├── state/        # State management
│   │   └── mcp/          # MCP client
│   ├── requirements.txt
│   └── Dockerfile
│
├── agents/               # Kotlin microservices
│   ├── db-agent/        # Database operations
│   ├── cache-agent/     # Cache operations
│   └── notification-agent/ # Notification operations
│
├── shared/              # Shared protocols and types
│   └── mcp-protocol/
│
└── docker-compose.yml
```

## Usage Example

```python
from orchestrator import Graph, Task

# Define a workflow graph
graph = Graph()

# Add tasks with dependencies
graph.add_task(Task(
    name="fetch_user",
    agent="db-agent",
    tool="query",
    params={"table": "users", "id": 123}
))

graph.add_task(Task(
    name="cache_user",
    agent="cache-agent",
    tool="set",
    params={"key": "user:123", "value": "${fetch_user.result}"},
    depends_on=["fetch_user"]
))

graph.add_task(Task(
    name="notify_user",
    agent="notification-agent",
    tool="send_email",
    params={"to": "${fetch_user.result.email}", "subject": "Welcome!"},
    depends_on=["fetch_user"]
))

# Execute the graph
result = await graph.execute()
```

## Architecture Decisions

### Why MCP?
- Standardized protocol for AI/agent communication
- Self-describing tools with JSON schemas
- Built-in support for streaming and progress
- Growing ecosystem support

### Why Python + Kotlin?
- Python: Rich AI/ML libraries, great for orchestration
- Kotlin: Type-safe, performant, great for microservices
- Demonstrates cross-language agent collaboration

### Design Principles
1. **Simplicity**: Easy to understand and extend
2. **Type Safety**: Strong typing where possible
3. **Observability**: Built-in logging and tracing
4. **Resilience**: Retry logic and error handling
5. **Zero Config**: Works out of the box with Docker Compose

## API Documentation

See individual service documentation:
- [Orchestrator API](./orchestrator/README.md)
- [DB Agent](./agents/db-agent/README.md)
- [Cache Agent](./agents/cache-agent/README.md)
- [Notification Agent](./agents/notification-agent/README.md)

## Development

### Running Locally

#### Orchestrator
```bash
cd orchestrator
pip install -r requirements.txt
python -m uvicorn src.main:app --reload
```

#### Kotlin Agents
```bash
cd agents/db-agent
./gradlew run
```

### Adding a New Agent

1. Create a new Kotlin microservice in `agents/`
2. Implement MCP tool endpoints
3. Add service to `docker-compose.yml`
4. Register with orchestrator (automatic via service discovery)

## License

MIT

# Architecture Documentation

## Overview

The Multi-Agent Collaboration Framework is designed as a microservices-based system where a Python orchestrator coordinates multiple Kotlin agents through the Model Context Protocol (MCP).

## System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         CLIENT LAYER                             │
│  (HTTP REST API, Python Examples, External Applications)        │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         │ HTTP/JSON
                         │
┌────────────────────────▼────────────────────────────────────────┐
│                    PYTHON ORCHESTRATOR                           │
│                      (Port 8000)                                 │
│                                                                  │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────┐       │
│  │    Graph    │  │     MCP      │  │     State       │       │
│  │   Planner   │  │    Client    │  │    Manager      │       │
│  │             │  │              │  │                 │       │
│  │ • DAG Exec  │  │ • Discovery  │  │ • Versioning    │       │
│  │ • Parallel  │  │ • Tool Call  │  │ • History       │       │
│  │ • Retry     │  │ • Agents     │  │ • Rollback      │       │
│  └─────────────┘  └──────────────┘  └─────────────────┘       │
│                                                                  │
└──────┬────────────────┬─────────────────┬──────────────────────┘
       │                │                 │
       │ MCP Protocol   │ MCP Protocol    │ MCP Protocol
       │ (JSON-RPC)     │ (JSON-RPC)      │ (JSON-RPC)
       │                │                 │
┌──────▼──────┐  ┌──────▼──────┐   ┌─────▼──────┐
│  DB Agent   │  │ Cache Agent │   │ Notif Agent│
│  (Port 8001)│  │ (Port 8002) │   │ (Port 8003)│
│             │  │             │   │            │
│ • Query     │  │ • Get/Set   │   │ • Email    │
│ • Insert    │  │ • Delete    │   │ • Slack    │
│ • Update    │  │ • Keys      │   │ • SMS      │
│ • Delete    │  │ • Stats     │   │ • History  │
└─────────────┘  └─────────────┘   └────────────┘
      │                 │                  │
      │ Exposed ORM     │ ConcurrentMap    │ In-Memory
      │ H2 Database     │                  │
      │                 │                  │
```

## Component Details

### 1. Orchestrator (Python + FastAPI)

**Responsibilities:**
- Accept workflow definitions via REST API
- Build and validate task dependency graphs
- Execute tasks in optimal order (parallel where possible)
- Manage shared state across tasks
- Handle retries and error recovery
- Coordinate agent communication

**Key Technologies:**
- FastAPI for REST API
- NetworkX for graph algorithms
- Pydantic for data validation
- HTTPX for async HTTP calls

**API Endpoints:**
- `POST /execute` - Execute a task graph
- `POST /tools/call` - Direct tool invocation
- `GET /agents` - List registered agents
- `GET /state` - Get shared state
- `POST /state` - Update shared state

### 2. Agents (Kotlin + Ktor)

**Common Structure:**
Each agent is a self-contained microservice that:
- Exposes MCP-compliant endpoints
- Implements domain-specific tools
- Returns standardized responses
- Handles its own errors

**Agent Types:**

#### DB Agent
- **Purpose**: Database operations
- **Tools**: query, insert, update, delete
- **Storage**: H2 in-memory database
- **ORM**: Exposed SQL framework

#### Cache Agent
- **Purpose**: Caching operations
- **Tools**: get, set, delete, exists, clear, keys, stats
- **Storage**: ConcurrentHashMap with TTL
- **Features**: Automatic expiration, thread-safe

#### Notification Agent
- **Purpose**: Send notifications
- **Tools**: send_email, send_slack, send_sms, get_history
- **Storage**: In-memory notification log
- **Note**: Simulated for demo (easily swappable)

### 3. MCP Protocol Layer

**Protocol Specification:**

MCP (Model Context Protocol) provides a standardized way for agents to:
- Describe available tools
- Define input schemas
- Execute tools with type safety
- Return structured results

**Message Format:**

Tool Discovery:
```json
{
  "jsonrpc": "2.0",
  "method": "tools/list",
  "result": {
    "tools": [{
      "name": "tool_name",
      "description": "What it does",
      "inputSchema": {...}
    }]
  }
}
```

Tool Execution:
```json
{
  "jsonrpc": "2.0",
  "method": "tools/call",
  "params": {
    "name": "tool_name",
    "arguments": {...}
  }
}
```

## Data Flow

### Workflow Execution Flow

1. **Client → Orchestrator**: Submit task graph
   ```
   POST /execute with task definitions
   ```

2. **Orchestrator**: Build & validate graph
   - Create DAG from task dependencies
   - Validate no cycles exist
   - Determine execution levels

3. **Orchestrator**: Execute tasks by level
   ```
   Level 1: [task_a, task_b]      # Parallel
   Level 2: [task_c]              # Depends on Level 1
   Level 3: [task_d, task_e]      # Parallel
   ```

4. **Orchestrator → Agent**: Call tools
   ```
   POST http://agent:port/mcp/tools/call
   ```

5. **Agent**: Execute & respond
   ```
   Return result with success/error
   ```

6. **Orchestrator**: Update state
   ```
   Store task results in shared state
   ```

7. **Orchestrator → Client**: Return results
   ```
   Return execution summary with all task results
   ```

### State Management Flow

```
Task 1 completes → State version 1 created → Store result
Task 2 reads → Get from state → Use in execution
Task 2 completes → State version 2 created → Store result
```

State history maintained for debugging and rollback.

## Execution Model

### Task Dependency Resolution

Tasks are executed based on their dependencies using topological sorting:

```python
# Example graph
A → B → D
A → C → D

# Execution order
Level 1: [A]           # No dependencies
Level 2: [B, C]        # Depend on A (parallel)
Level 3: [D]           # Depends on B and C
```

### Parallel Execution

Tasks at the same level execute in parallel using asyncio:

```python
await asyncio.gather(
    execute_task("B"),
    execute_task("C")
)
```

### Retry Mechanism

Failed tasks are retried with exponential backoff:

```python
for attempt in range(retry_count):
    try:
        result = await execute()
        return result
    except:
        await asyncio.sleep(2 ** attempt)
```

## Communication Patterns

### 1. Request/Response
Most common pattern for tool calls:
```
Orchestrator → Agent: Execute tool
Agent → Orchestrator: Return result
```

### 2. State Sharing
Tasks communicate via shared state:
```
Task A → State: Store data
Task B → State: Read data
```

### 3. Conditional Execution
Tasks execute based on state:
```
if state["condition"]:
    execute_task()
```

## Deployment Architecture

### Docker Compose (Development)

```
┌─────────────────────────────────────┐
│         Docker Network              │
│   (multi-agent-network)             │
│                                     │
│  ┌──────────────┐                  │
│  │ Orchestrator │                  │
│  │   :8000      │                  │
│  └──────┬───────┘                  │
│         │                           │
│  ┌──────┴───────┬──────────┐       │
│  │              │          │       │
│  ▼              ▼          ▼       │
│ ┌───┐        ┌───┐      ┌───┐     │
│ │DB │        │Cch│      │Ntf│     │
│ │:01│        │:02│      │:03│     │
│ └───┘        └───┘      └───┘     │
│                                     │
└─────────────────────────────────────┘
```

### Production Deployment (Kubernetes)

```
┌─────────────────────────────────────┐
│        Load Balancer                │
└──────────┬──────────────────────────┘
           │
┌──────────▼──────────────────────────┐
│    Orchestrator (Replicas: 3)       │
│    • Auto-scaling                   │
│    • Health checks                  │
│    • Service mesh                   │
└──────────┬──────────────────────────┘
           │
     ┌─────┴─────┬──────────┐
     │           │          │
┌────▼───┐  ┌───▼────┐  ┌──▼─────┐
│DB Agent│  │Cache   │  │Notif   │
│(Scaled)│  │(Scaled)│  │(Scaled)│
└────┬───┘  └───┬────┘  └──┬─────┘
     │          │           │
     ▼          ▼           ▼
  [DB]      [Redis]     [AWS SES]
```

## Scalability Considerations

### Horizontal Scaling

1. **Orchestrator**: Stateless, can scale horizontally
   - Share state via Redis or similar
   - Use distributed locks for coordination

2. **Agents**: Completely independent
   - Scale each agent based on load
   - No cross-agent dependencies

### Vertical Scaling

- Increase resources for compute-heavy agents
- Optimize database queries
- Cache frequently accessed data

## Security

### Current (Development)
- No authentication (localhost only)
- No encryption
- No input validation (basic)

### Production Recommendations
- JWT/OAuth for API authentication
- TLS for all communication
- Input validation at all levels
- Rate limiting
- Network policies (Kubernetes)
- Secret management (Vault, AWS Secrets)

## Monitoring & Observability

### Logging
- Structured JSON logs
- Correlation IDs across services
- Different log levels

### Metrics (Recommended)
- Task execution time
- Success/failure rates
- Agent response times
- Queue depths

### Tracing (Recommended)
- OpenTelemetry integration
- Distributed tracing
- Span tracking across services

## Extension Points

### 1. Add New Agent
- Create Kotlin microservice
- Implement MCP endpoints
- Add to docker-compose.yml
- Register in orchestrator

### 2. Add New Tool to Existing Agent
- Add tool definition to `list()` method
- Implement handler in `call()` method
- Update documentation

### 3. Custom State Backend
- Implement StateManager interface
- Replace in-memory implementation
- Use Redis, PostgreSQL, etc.

### 4. Custom Graph Executor
- Extend Graph class
- Override execution logic
- Add custom scheduling algorithms

## Design Principles

1. **Separation of Concerns**: Each agent has one responsibility
2. **Loose Coupling**: Agents communicate via standardized protocol
3. **Fail Fast**: Validate early, fail with clear errors
4. **Observable**: Extensive logging and error reporting
5. **Extensible**: Easy to add new agents and tools
6. **Stateless Agents**: State managed centrally by orchestrator
7. **Type Safety**: Strong typing in Kotlin, type hints in Python

## Trade-offs

### Current Design Decisions

| Decision | Pro | Con |
|----------|-----|-----|
| Python Orchestrator | Rich ecosystem, easy graphs | GIL limits parallelism |
| Kotlin Agents | Type-safe, performant | Longer build times |
| MCP Protocol | Standardized, extensible | More verbose |
| In-memory State | Simple, fast | Not distributed |
| Docker Compose | Easy local dev | Not production-ready |

## Future Enhancements

1. **Distributed State**: Redis or similar for multi-orchestrator
2. **Event Streaming**: Kafka for async communication
3. **CQRS**: Separate read/write paths
4. **Saga Pattern**: Long-running transactions
5. **Circuit Breakers**: Resilience patterns
6. **Service Mesh**: Istio/Linkerd for advanced networking

## References

- [Model Context Protocol](https://modelcontextprotocol.io/)
- [FastAPI Documentation](https://fastapi.tiangolo.com/)
- [Ktor Documentation](https://ktor.io/)
- [NetworkX Graph Library](https://networkx.org/)
- [Microservices Patterns](https://microservices.io/patterns/)

# Multi-Agent Framework Tutorial

This tutorial will guide you through understanding and extending the framework.

## Table of Contents

1. [Core Concepts](#core-concepts)
2. [Quick Start](#quick-start)
3. [Understanding Task Graphs](#understanding-task-graphs)
4. [MCP Protocol](#mcp-protocol)
5. [Creating a Custom Agent](#creating-a-custom-agent)
6. [Advanced Patterns](#advanced-patterns)

## Core Concepts

### 1. Orchestrator
The orchestrator is the central coordinator that:
- Defines task execution graphs
- Manages dependencies between tasks
- Maintains shared state
- Handles retries and errors

### 2. Agents
Agents are specialized microservices that:
- Expose tools via MCP protocol
- Perform specific domain tasks (DB, cache, notifications)
- Run independently and can scale separately

### 3. MCP (Model Context Protocol)
MCP is the communication layer:
- Standardized JSON-RPC interface
- Self-describing tools with schemas
- Type-safe parameter validation

### 4. Task Graphs
Directed acyclic graphs (DAGs) that:
- Define workflow execution order
- Support parallel and sequential execution
- Enable complex multi-agent orchestration

## Quick Start

### 1. Start the System

```bash
# Using Docker Compose
docker compose up

# Or using Make
make up
```

Wait for all services to be healthy (~30 seconds).

### 2. Verify Services

```bash
# Check health
make health

# Or manually
curl http://localhost:8000/health  # Orchestrator
curl http://localhost:8001/health  # DB Agent
curl http://localhost:8002/health  # Cache Agent
curl http://localhost:8003/health  # Notification Agent
```

### 3. Run Examples

```bash
# Simple workflow
python3 examples/simple_workflow.py

# Complex workflow
python3 examples/complex_workflow.py

# Direct tool calls
python3 examples/direct_tool_call.py
```

## Understanding Task Graphs

### Basic Task Structure

```python
{
    "name": "task_name",          # Unique identifier
    "agent": "db-agent",           # Which agent to use
    "tool": "query",               # Which tool to call
    "params": {                    # Tool parameters
        "table": "users"
    },
    "depends_on": [],              # Task dependencies
    "retry_count": 3,              # Retry attempts
    "timeout": 30                  # Timeout in seconds
}
```

### Dependency Management

Tasks execute based on their dependencies:

```python
# Sequential execution
Task A → Task B → Task C

# Parallel execution
       → Task B
Task A → Task C
       → Task D

# Complex graph
Task A → Task B → Task D
      → Task C ↗
```

### State Interpolation

Reference previous task results using `${task.result}`:

```python
{
    "name": "cache_user",
    "params": {
        "key": "user:123",
        "value": "${fetch_user.result}"  # Uses result from fetch_user
    },
    "depends_on": ["fetch_user"]
}
```

### Conditional Execution

Execute tasks conditionally:

```python
{
    "name": "notify_vip",
    "tool": "send_email",
    "condition": "state['user.status'] == 'vip'",
    "depends_on": ["fetch_user"]
}
```

## MCP Protocol

### Tool Discovery

Each agent exposes a `/mcp/tools/list` endpoint:

```json
{
    "jsonrpc": "2.0",
    "method": "tools/list",
    "result": {
        "tools": [
            {
                "name": "query",
                "description": "Query database",
                "inputSchema": {
                    "type": "object",
                    "properties": {...},
                    "required": [...]
                }
            }
        ]
    }
}
```

### Tool Execution

Call tools via `/mcp/tools/call`:

```json
{
    "jsonrpc": "2.0",
    "method": "tools/call",
    "params": {
        "name": "query",
        "arguments": {
            "table": "users"
        }
    }
}
```

## Creating a Custom Agent

Let's create a Weather Agent that provides weather information.

### 1. Create Directory Structure

```bash
mkdir -p agents/weather-agent/src/main/kotlin/com/multiagent/weather
```

### 2. Create `build.gradle.kts`

```kotlin
plugins {
    kotlin("jvm") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
    application
}

dependencies {
    implementation("io.ktor:ktor-server-core:2.3.7")
    implementation("io.ktor:ktor-server-netty:2.3.7")
    implementation("io.ktor:ktor-server-content-negotiation:2.3.7")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.7")
    implementation("ch.qos.logback:logback-classic:1.4.14")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
}

application {
    mainClass.set("com.multiagent.weather.ApplicationKt")
}
```

### 3. Create `Application.kt`

```kotlin
package com.multiagent.weather

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.routing.*
import io.ktor.server.response.*

fun main() {
    embeddedServer(Netty, port = 8004, host = "0.0.0.0") {
        routing {
            get("/health") {
                call.respond(mapOf("status" to "healthy"))
            }

            post("/mcp/tools/list") {
                call.respond(mapOf(
                    "jsonrpc" to "2.0",
                    "result" to mapOf(
                        "tools" to listOf(
                            mapOf(
                                "name" to "get_weather",
                                "description" to "Get weather for a location",
                                "inputSchema" to mapOf(
                                    "type" to "object",
                                    "properties" to mapOf(
                                        "location" to mapOf(
                                            "type" to "string"
                                        )
                                    )
                                )
                            )
                        )
                    )
                ))
            }

            post("/mcp/tools/call") {
                // Implement tool logic here
                call.respond(mapOf(
                    "jsonrpc" to "2.0",
                    "result" to mapOf(
                        "temperature" to 72,
                        "condition" to "sunny"
                    )
                ))
            }
        }
    }.start(wait = true)
}
```

### 4. Create Dockerfile

```dockerfile
FROM gradle:8.5-jdk17 AS build
WORKDIR /app
COPY build.gradle.kts settings.gradle.kts ./
COPY src/ ./src/
RUN gradle build --no-daemon

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/build/libs/*.jar app.jar
EXPOSE 8004
CMD ["java", "-jar", "app.jar"]
```

### 5. Add to `docker-compose.yml`

```yaml
  weather-agent:
    build:
      context: ./agents/weather-agent
    container_name: weather-agent
    ports:
      - "8004:8004"
    networks:
      - multi-agent-network
```

### 6. Register in Orchestrator

Update `orchestrator/src/main.py`:

```python
agents = [
    ...
    ("weather-agent", "http://weather-agent:8004"),
]
```

### 7. Use in Workflows

```python
{
    "name": "get_weather",
    "agent": "weather-agent",
    "tool": "get_weather",
    "params": {"location": "San Francisco"}
}
```

## Advanced Patterns

### Pattern 1: Fan-Out / Fan-In

Execute multiple tasks in parallel, then aggregate:

```python
# Fan-out: Query multiple sources
Task A → Query DB
      → Query Cache
      → Query API

# Fan-in: Aggregate results
All queries → Aggregate → Process
```

### Pattern 2: Retry with Backoff

```python
{
    "retry_count": 5,
    "timeout": 30,
    # Exponential backoff: 2s, 4s, 8s, 16s, 32s
}
```

### Pattern 3: Conditional Branching

```python
Fetch User → Check Status
           ↓
    If VIP: Send premium email
    Else: Send standard email
```

### Pattern 4: State Management

```python
# Task 1: Store data
state_manager.set("user_id", 123)

# Task 2: Use stored data
{
    "params": {
        "id": "${user_id}"
    }
}
```

### Pattern 5: Error Handling

```python
# Define fallback tasks
Try: Primary API
Fallback: Cached data
Fallback: Default value
```

## Best Practices

1. **Keep tasks atomic**: Each task should do one thing well
2. **Use meaningful names**: Task names should describe their purpose
3. **Handle errors gracefully**: Use retry logic and fallbacks
4. **Monitor state size**: Don't store large objects in state
5. **Use timeouts**: Prevent hanging tasks
6. **Log extensively**: Use structured logging for debugging
7. **Version your APIs**: MCP tools should be versioned
8. **Test independently**: Each agent should be testable in isolation

## Troubleshooting

### Services won't start
```bash
# Check logs
docker compose logs

# Rebuild from scratch
docker compose down -v
docker compose build --no-cache
docker compose up
```

### Agent not registered
```bash
# Check network connectivity
docker compose exec orchestrator ping db-agent

# Verify health endpoints
curl http://localhost:8001/health
```

### Task execution fails
```bash
# Check orchestrator logs
docker compose logs orchestrator

# Check agent logs
docker compose logs db-agent

# Verify tool parameters
curl -X POST http://localhost:8000/agents
```

## Next Steps

1. Add your own custom agents
2. Implement real integrations (PostgreSQL, Redis, etc.)
3. Add authentication and authorization
4. Implement observability (metrics, tracing)
5. Deploy to production (Kubernetes, AWS ECS)

## Resources

- [MCP Specification](https://modelcontextprotocol.io/)
- [Ktor Documentation](https://ktor.io/)
- [FastAPI Documentation](https://fastapi.tiangolo.com/)
- [NetworkX Documentation](https://networkx.org/)

Happy building! 🚀

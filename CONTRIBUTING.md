# Contributing to Multi-Agent Framework

Thank you for your interest in contributing! This guide will help you get started.

## Development Setup

### Prerequisites

- Docker & Docker Compose
- Python 3.11+
- JDK 17+
- Gradle 8.5+

### Local Development

1. **Clone the repository**
   ```bash
   git clone <repo-url>
   cd multi-agent-collaboration
   ```

2. **Start with Docker Compose**
   ```bash
   docker compose up --build
   ```

3. **Or run services locally**

   **Orchestrator:**
   ```bash
   cd orchestrator
   pip install -r requirements.txt
   python -m uvicorn src.main:app --reload
   ```

   **DB Agent:**
   ```bash
   cd agents/db-agent
   ./gradlew run
   ```

## Project Structure

```
.
├── orchestrator/          # Python orchestration service
│   ├── src/
│   │   ├── graph/        # Task graph execution
│   │   ├── mcp/          # MCP client
│   │   └── state/        # State management
│   └── Dockerfile
│
├── agents/               # Kotlin microservices
│   ├── db-agent/
│   ├── cache-agent/
│   └── notification-agent/
│
├── examples/             # Example workflows
├── docker-compose.yml
└── README.md
```

## Adding a New Agent

### 1. Create Agent Structure

```bash
mkdir -p agents/my-agent/src/main/kotlin/com/multiagent/myagent
cd agents/my-agent
```

### 2. Create `build.gradle.kts`

```kotlin
plugins {
    kotlin("jvm") version "1.9.22"
    kotlin("plugin.serialization") version "1.9.22"
    application
}

group = "com.multiagent"
version = "1.0.0"

repositories {
    mavenCentral()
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
    mainClass.set("com.multiagent.myagent.ApplicationKt")
}
```

### 3. Implement MCP Interface

Your agent must implement two endpoints:

**POST /mcp/tools/list**
Returns available tools:
```kotlin
post("/mcp/tools/list") {
    call.respond(mapOf(
        "jsonrpc" to "2.0",
        "result" to mapOf(
            "tools" to listOf(
                mapOf(
                    "name" to "my_tool",
                    "description" to "What this tool does",
                    "inputSchema" to mapOf(
                        "type" to "object",
                        "properties" to mapOf(
                            "param1" to mapOf("type" to "string")
                        ),
                        "required" to listOf("param1")
                    )
                )
            )
        )
    ))
}
```

**POST /mcp/tools/call**
Executes tools:
```kotlin
post("/mcp/tools/call") {
    val request = call.receive<MCPToolCallRequest>()
    val result = when (request.params.name) {
        "my_tool" -> handleMyTool(request.params.arguments)
        else -> throw IllegalArgumentException("Unknown tool")
    }
    call.respond(mapOf("jsonrpc" to "2.0", "result" to result))
}
```

### 4. Add to Docker Compose

```yaml
my-agent:
  build:
    context: ./agents/my-agent
  container_name: my-agent
  ports:
    - "8004:8004"
  networks:
    - multi-agent-network
```

### 5. Register in Orchestrator

Update `orchestrator/src/main.py`:

```python
agents = [
    ...
    ("my-agent", "http://my-agent:8004"),
]
```

## Code Style

### Python
- Follow PEP 8
- Use type hints
- Document with docstrings
- Format with black (line length 100)

### Kotlin
- Follow Kotlin coding conventions
- Use meaningful names
- Document public APIs
- Format with ktlint

## Testing

### Unit Tests

**Python:**
```bash
cd orchestrator
pytest tests/
```

**Kotlin:**
```bash
cd agents/db-agent
./gradlew test
```

### Integration Tests

```bash
# Start services
docker compose up -d

# Run integration tests
./test.sh
```

## Pull Request Process

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Make your changes
4. Add tests
5. Update documentation
6. Commit your changes (`git commit -m 'Add amazing feature'`)
7. Push to the branch (`git push origin feature/amazing-feature`)
8. Open a Pull Request

### PR Checklist

- [ ] Code follows style guidelines
- [ ] Tests added/updated
- [ ] Documentation updated
- [ ] All tests pass
- [ ] Docker build succeeds
- [ ] No breaking changes (or documented)

## Commit Messages

Follow conventional commits:

- `feat: Add new feature`
- `fix: Fix bug`
- `docs: Update documentation`
- `refactor: Refactor code`
- `test: Add tests`
- `chore: Update dependencies`

## Architecture Decisions

When adding significant features, consider:

1. **Scalability**: Can this scale horizontally?
2. **Fault Tolerance**: What happens if it fails?
3. **Observability**: Can we monitor/debug this?
4. **Backwards Compatibility**: Does this break existing workflows?

## Common Tasks

### Add a new Python dependency
```bash
cd orchestrator
pip install <package>
pip freeze > requirements.txt
```

### Add a new Kotlin dependency
Update `build.gradle.kts`:
```kotlin
dependencies {
    implementation("group:artifact:version")
}
```

### Update Docker images
```bash
docker compose build --no-cache
docker compose up
```

### View logs
```bash
docker compose logs -f [service-name]
```

## Questions?

- Open an issue for bugs
- Start a discussion for features
- Check existing issues/PRs first

## License

By contributing, you agree that your contributions will be licensed under the MIT License.

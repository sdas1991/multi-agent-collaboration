# Quick Start Guide

Get the multi-agent framework running in under 5 minutes!

## Prerequisites

- Docker & Docker Compose installed
- Python 3.11+ (for running examples)
- 8GB RAM recommended

## Step 1: Start the Framework

```bash
# Clone the repository
git clone <repo-url>
cd multi-agent-collaboration

# Start all services
docker compose up
```

Wait for all services to start (~30 seconds). You should see:
```
✓ orchestrator running
✓ db-agent running
✓ cache-agent running
✓ notification-agent running
```

## Step 2: Verify Services

Open a new terminal and run:

```bash
# Check service health
curl http://localhost:8000/health
curl http://localhost:8001/health
curl http://localhost:8002/health
curl http://localhost:8003/health
```

All should return `{"status": "healthy"}`.

## Step 3: List Available Agents

```bash
curl http://localhost:8000/agents | jq
```

You should see all three agents with their available tools.

## Step 4: Run Your First Workflow

Create a file `my_workflow.py`:

```python
import asyncio
import httpx

async def main():
    graph = {
        "tasks": [
            {
                "name": "get_user",
                "agent": "db-agent",
                "tool": "query",
                "params": {"table": "users", "id": 123}
            },
            {
                "name": "cache_user",
                "agent": "cache-agent",
                "tool": "set",
                "params": {
                    "key": "user:123",
                    "value": "John Doe",
                    "ttl": 300
                },
                "depends_on": ["get_user"]
            },
            {
                "name": "send_welcome",
                "agent": "notification-agent",
                "tool": "send_email",
                "params": {
                    "to": "john@example.com",
                    "subject": "Welcome!",
                    "body": "Thanks for using our service!"
                },
                "depends_on": ["get_user"]
            }
        ]
    }

    async with httpx.AsyncClient() as client:
        response = await client.post(
            "http://localhost:8000/execute",
            json=graph,
            timeout=30.0
        )
        result = response.json()
        print(f"Success: {result['success']}")
        print(f"Execution time: {result['execution_time']:.2f}s")

        for task_name, task_result in result['tasks'].items():
            print(f"\n{task_name}: {task_result['status']}")
            if task_result.get('result'):
                print(f"  Result: {task_result['result']}")

asyncio.run(main())
```

Run it:
```bash
python my_workflow.py
```

## Step 5: Try the Example Workflows

The framework includes three example workflows:

```bash
# Simple workflow (query → cache → notify)
python examples/simple_workflow.py

# Complex workflow (parallel execution, multiple dependencies)
python examples/complex_workflow.py

# Direct tool calls (no graph)
python examples/direct_tool_call.py
```

## Step 6: Explore the API

Visit the API documentation (once services are running):

```bash
# List all agents
curl http://localhost:8000/agents | jq

# Get current state
curl http://localhost:8000/state | jq

# Call a tool directly
curl -X POST http://localhost:8000/tools/call \
  -H "Content-Type: application/json" \
  -d '{
    "agent": "cache-agent",
    "tool": "set",
    "params": {"key": "hello", "value": "world", "ttl": 60}
  }' | jq

# Get the cached value
curl -X POST http://localhost:8000/tools/call \
  -H "Content-Type: application/json" \
  -d '{
    "agent": "cache-agent",
    "tool": "get",
    "params": {"key": "hello"}
  }' | jq
```

## Understanding the Output

When you execute a workflow, you'll see:

```json
{
  "success": true,
  "execution_time": 1.23,
  "tasks": {
    "get_user": {
      "status": "completed",
      "result": {"id": 123, "name": "John Doe", ...}
    },
    "cache_user": {
      "status": "completed",
      "result": {"success": true, "message": "Value cached"}
    }
  },
  "final_state": {
    "get_user.result": {...},
    "cache_user.result": {...}
  }
}
```

## Common Commands

```bash
# Start services
docker compose up -d

# Stop services
docker compose down

# View logs
docker compose logs -f

# Rebuild and restart
docker compose up --build

# Run tests
./test.sh

# Clean everything
docker compose down -v
docker system prune -f
```

## What's Next?

- **Read the [Tutorial](TUTORIAL.md)** to understand the framework deeply
- **Check [Architecture](ARCHITECTURE.md)** for system design
- **Read [Contributing](CONTRIBUTING.md)** to add your own agents
- **Explore examples/** for more complex workflows

## Troubleshooting

### Services won't start
```bash
# Check if ports are available
lsof -i :8000
lsof -i :8001
lsof -i :8002
lsof -i :8003

# Check Docker logs
docker compose logs
```

### Agent not responding
```bash
# Check container status
docker compose ps

# Restart specific service
docker compose restart db-agent

# Check logs
docker compose logs db-agent
```

### Workflow fails
```bash
# Check orchestrator logs
docker compose logs orchestrator

# Verify agent is registered
curl http://localhost:8000/agents | jq

# Test tool directly
curl -X POST http://localhost:8001/mcp/tools/list | jq
```

## Need Help?

- Check the [FAQ](README.md#faq)
- Read the [Tutorial](TUTORIAL.md)
- Open an issue on GitHub
- Read the logs: `docker compose logs`

## Success! 🎉

You now have a working multi-agent orchestration framework!

Try modifying the examples, creating your own workflows, or adding new agents.

Happy coding! 🚀

"""
Example: Simple workflow demonstrating multi-agent collaboration.

This example shows how to:
1. Query user data from the database
2. Cache the result
3. Send a notification to the user
"""

import asyncio
import httpx


async def run_simple_workflow():
    """Execute a simple multi-agent workflow."""

    # Define the task graph
    graph_request = {
        "tasks": [
            {
                "name": "fetch_user",
                "agent": "db-agent",
                "tool": "query",
                "params": {
                    "table": "users",
                    "id": 123
                },
                "depends_on": []
            },
            {
                "name": "cache_user",
                "agent": "cache-agent",
                "tool": "set",
                "params": {
                    "key": "user:123",
                    "value": "${fetch_user.result}",
                    "ttl": 300
                },
                "depends_on": ["fetch_user"]
            },
            {
                "name": "notify_user",
                "agent": "notification-agent",
                "tool": "send_email",
                "params": {
                    "to": "john@example.com",
                    "subject": "Account Update",
                    "body": "Your account has been accessed."
                },
                "depends_on": ["fetch_user"]
            }
        ]
    }

    # Execute the workflow
    async with httpx.AsyncClient() as client:
        print("Executing workflow...")
        response = await client.post(
            "http://localhost:8000/execute",
            json=graph_request,
            timeout=30.0
        )

        result = response.json()

        print(f"\n✅ Workflow completed in {result['execution_time']:.2f}s")
        print(f"Success: {result['success']}\n")

        # Print task results
        for task_name, task_result in result['tasks'].items():
            status = task_result['status']
            emoji = "✅" if status == "completed" else "❌"
            print(f"{emoji} {task_name}: {status}")

            if task_result.get('result'):
                print(f"   Result: {task_result['result']}")

        print(f"\nFinal state: {result['final_state']}")


if __name__ == "__main__":
    asyncio.run(run_simple_workflow())

"""
Example: Complex workflow with parallel execution and conditional logic.

This example demonstrates:
1. Parallel task execution
2. Complex dependencies
3. State management
4. Error handling
"""

import asyncio
import httpx


async def run_complex_workflow():
    """Execute a complex e-commerce order workflow."""

    # Define a complex task graph
    graph_request = {
        "tasks": [
            # Step 1: Fetch user and product in parallel
            {
                "name": "fetch_user",
                "agent": "db-agent",
                "tool": "query",
                "params": {
                    "table": "users",
                    "id": 123
                }
            },
            {
                "name": "fetch_product",
                "agent": "db-agent",
                "tool": "query",
                "params": {
                    "table": "products",
                    "id": 1
                }
            },

            # Step 2: Cache both (parallel, depends on fetch)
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
                "name": "cache_product",
                "agent": "cache-agent",
                "tool": "set",
                "params": {
                    "key": "product:1",
                    "value": "${fetch_product.result}",
                    "ttl": 300
                },
                "depends_on": ["fetch_product"]
            },

            # Step 3: Create order (depends on both fetches)
            {
                "name": "create_order",
                "agent": "db-agent",
                "tool": "insert",
                "params": {
                    "table": "orders",
                    "data": {
                        "userId": 123,
                        "productId": 1,
                        "quantity": 2,
                        "total": 1999.98
                    }
                },
                "depends_on": ["fetch_user", "fetch_product"]
            },

            # Step 4: Send notifications (parallel, depends on order)
            {
                "name": "send_email_confirmation",
                "agent": "notification-agent",
                "tool": "send_email",
                "params": {
                    "to": "john@example.com",
                    "subject": "Order Confirmation",
                    "body": "Your order has been placed successfully!"
                },
                "depends_on": ["create_order"]
            },
            {
                "name": "send_slack_notification",
                "agent": "notification-agent",
                "tool": "send_slack",
                "params": {
                    "channel": "#orders",
                    "message": "New order created: Order ID ${create_order.result.id}"
                },
                "depends_on": ["create_order"]
            },
            {
                "name": "send_sms",
                "agent": "notification-agent",
                "tool": "send_sms",
                "params": {
                    "to": "+1234567890",
                    "message": "Your order has been confirmed!"
                },
                "depends_on": ["create_order"]
            }
        ]
    }

    # Execute the workflow
    async with httpx.AsyncClient() as client:
        print("🚀 Executing complex e-commerce workflow...\n")

        response = await client.post(
            "http://localhost:8000/execute",
            json=graph_request,
            timeout=60.0
        )

        result = response.json()

        print(f"\n{'='*60}")
        print(f"✅ Workflow completed in {result['execution_time']:.2f}s")
        print(f"Success: {result['success']}")
        print(f"{'='*60}\n")

        # Print task results organized by level
        print("Task Execution Details:")
        print("-" * 60)

        for task_name, task_result in result['tasks'].items():
            status = task_result['status']
            emoji = {
                'completed': '✅',
                'failed': '❌',
                'pending': '⏳',
                'running': '▶️'
            }.get(status, '❓')

            print(f"\n{emoji} {task_name}")
            print(f"   Status: {status}")

            if task_result.get('result'):
                print(f"   Result: {task_result['result']}")

            if task_result.get('error'):
                print(f"   Error: {task_result['error']}")

        print(f"\n{'='*60}")
        print("Final State:")
        print("-" * 60)
        for key, value in result['final_state'].items():
            print(f"{key}: {value}")
        print(f"{'='*60}\n")


if __name__ == "__main__":
    asyncio.run(run_complex_workflow())

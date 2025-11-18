"""
Example: Direct tool calls without using the graph executor.

This shows how to call individual agent tools directly.
"""

import asyncio
import httpx


async def demonstrate_direct_calls():
    """Demonstrate direct tool calls to agents."""

    async with httpx.AsyncClient() as client:
        base_url = "http://localhost:8000"

        print("=" * 60)
        print("Direct Tool Calls Demo")
        print("=" * 60)

        # 1. List all available agents and tools
        print("\n1. Discovering available agents and tools...")
        response = await client.get(f"{base_url}/agents")
        agents = response.json()['agents']

        for agent_name, agent_info in agents.items():
            print(f"\n📦 {agent_name} ({agent_info['url']})")
            for tool in agent_info['tools']:
                print(f"   - {tool['name']}: {tool['description']}")

        # 2. Direct DB query
        print("\n\n2. Calling db-agent to query users...")
        response = await client.post(
            f"{base_url}/tools/call",
            json={
                "agent": "db-agent",
                "tool": "query",
                "params": {
                    "table": "users"
                }
            }
        )
        result = response.json()
        print(f"✅ Result: {result['result']}")

        # 3. Cache operations
        print("\n\n3. Cache operations...")

        # Set value
        print("   Setting cache value...")
        await client.post(
            f"{base_url}/tools/call",
            json={
                "agent": "cache-agent",
                "tool": "set",
                "params": {
                    "key": "test:key",
                    "value": "Hello, Multi-Agent!",
                    "ttl": 60
                }
            }
        )

        # Get value
        print("   Getting cache value...")
        response = await client.post(
            f"{base_url}/tools/call",
            json={
                "agent": "cache-agent",
                "tool": "get",
                "params": {
                    "key": "test:key"
                }
            }
        )
        result = response.json()
        print(f"✅ Cached value: {result['result']['value']}")

        # 4. Send notification
        print("\n\n4. Sending notification...")
        response = await client.post(
            f"{base_url}/tools/call",
            json={
                "agent": "notification-agent",
                "tool": "send_email",
                "params": {
                    "to": "demo@example.com",
                    "subject": "Test Notification",
                    "body": "This is a test notification from the multi-agent framework!"
                }
            }
        )
        result = response.json()
        print(f"✅ Notification sent: {result['result']['notification']['id']}")

        # 5. Check state
        print("\n\n5. Checking orchestrator state...")
        response = await client.get(f"{base_url}/state")
        state = response.json()
        print(f"State version: {state['version']}")
        print(f"State data: {state['state']}")

        print("\n" + "=" * 60)


if __name__ == "__main__":
    asyncio.run(demonstrate_direct_calls())

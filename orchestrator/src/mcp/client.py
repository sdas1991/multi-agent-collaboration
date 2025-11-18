"""MCP Client for communicating with Kotlin agents."""
import httpx
import logging
from typing import Any, Dict, List, Optional
from pydantic import BaseModel

logger = logging.getLogger(__name__)


class MCPTool(BaseModel):
    """Represents an MCP tool exposed by an agent."""
    name: str
    description: str
    input_schema: Dict[str, Any]


class MCPAgent(BaseModel):
    """Represents a connected MCP agent."""
    name: str
    url: str
    tools: List[MCPTool] = []


class MCPClient:
    """Client for communicating with MCP agents."""

    def __init__(self):
        self.agents: Dict[str, MCPAgent] = {}
        self.client = httpx.AsyncClient(timeout=30.0)

    async def register_agent(self, name: str, url: str) -> None:
        """Register an agent and discover its tools."""
        logger.info(f"Registering agent: {name} at {url}")

        try:
            # Discover tools from the agent
            tools = await self._discover_tools(url)

            agent = MCPAgent(name=name, url=url, tools=tools)
            self.agents[name] = agent

            logger.info(f"Registered agent {name} with {len(tools)} tools")
        except Exception as e:
            logger.error(f"Failed to register agent {name}: {e}")
            raise

    async def _discover_tools(self, url: str) -> List[MCPTool]:
        """Discover available tools from an agent."""
        try:
            response = await self.client.post(
                f"{url}/mcp/tools/list",
                json={"jsonrpc": "2.0", "id": 1, "method": "tools/list"}
            )
            response.raise_for_status()

            data = response.json()
            tools = []

            for tool_data in data.get("result", {}).get("tools", []):
                tools.append(MCPTool(
                    name=tool_data["name"],
                    description=tool_data["description"],
                    input_schema=tool_data["inputSchema"]
                ))

            return tools
        except Exception as e:
            logger.error(f"Failed to discover tools from {url}: {e}")
            return []

    async def call_tool(
        self,
        agent_name: str,
        tool_name: str,
        params: Dict[str, Any]
    ) -> Dict[str, Any]:
        """Call a tool on a specific agent."""
        if agent_name not in self.agents:
            raise ValueError(f"Agent {agent_name} not registered")

        agent = self.agents[agent_name]

        logger.info(f"Calling {agent_name}.{tool_name} with params: {params}")

        try:
            response = await self.client.post(
                f"{agent.url}/mcp/tools/call",
                json={
                    "jsonrpc": "2.0",
                    "id": 1,
                    "method": "tools/call",
                    "params": {
                        "name": tool_name,
                        "arguments": params
                    }
                }
            )
            response.raise_for_status()

            data = response.json()

            if "error" in data:
                raise Exception(f"Tool call failed: {data['error']}")

            result = data.get("result", {})
            logger.info(f"Tool call successful: {tool_name}")

            return result
        except Exception as e:
            logger.error(f"Failed to call {agent_name}.{tool_name}: {e}")
            raise

    def get_available_tools(self) -> Dict[str, List[str]]:
        """Get all available tools grouped by agent."""
        return {
            agent_name: [tool.name for tool in agent.tools]
            for agent_name, agent in self.agents.items()
        }

    async def close(self):
        """Close the HTTP client."""
        await self.client.aclose()

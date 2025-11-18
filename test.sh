#!/bin/bash

echo "=========================================="
echo "Multi-Agent Framework Test Suite"
echo "=========================================="
echo ""

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Function to check service health
check_service() {
    local name=$1
    local url=$2

    echo -n "Checking $name... "

    if curl -s -f "$url/health" > /dev/null 2>&1; then
        echo -e "${GREEN}✓ Healthy${NC}"
        return 0
    else
        echo -e "${RED}✗ Not responding${NC}"
        return 1
    fi
}

# Wait for services to be ready
echo "1. Checking service health..."
echo "   Waiting for services to start..."
sleep 15

check_service "Orchestrator" "http://localhost:8000" || exit 1
check_service "DB Agent" "http://localhost:8001" || exit 1
check_service "Cache Agent" "http://localhost:8002" || exit 1
check_service "Notification Agent" "http://localhost:8003" || exit 1

echo ""
echo "2. Testing agent discovery..."
response=$(curl -s http://localhost:8000/agents)
agent_count=$(echo "$response" | grep -o "db-agent" | wc -l)

if [ "$agent_count" -gt 0 ]; then
    echo -e "   ${GREEN}✓ Agents discovered successfully${NC}"
else
    echo -e "   ${RED}✗ Agent discovery failed${NC}"
    exit 1
fi

echo ""
echo "3. Testing direct tool calls..."

# Test DB query
echo -n "   Testing DB query... "
response=$(curl -s -X POST http://localhost:8000/tools/call \
    -H "Content-Type: application/json" \
    -d '{"agent":"db-agent","tool":"query","params":{"table":"users"}}')

if echo "$response" | grep -q "success"; then
    echo -e "${GREEN}✓${NC}"
else
    echo -e "${RED}✗${NC}"
    echo "Response: $response"
    exit 1
fi

# Test cache set
echo -n "   Testing cache set... "
response=$(curl -s -X POST http://localhost:8000/tools/call \
    -H "Content-Type: application/json" \
    -d '{"agent":"cache-agent","tool":"set","params":{"key":"test","value":"hello","ttl":60}}')

if echo "$response" | grep -q "success"; then
    echo -e "${GREEN}✓${NC}"
else
    echo -e "${RED}✗${NC}"
    exit 1
fi

# Test cache get
echo -n "   Testing cache get... "
response=$(curl -s -X POST http://localhost:8000/tools/call \
    -H "Content-Type: application/json" \
    -d '{"agent":"cache-agent","tool":"get","params":{"key":"test"}}')

if echo "$response" | grep -q "hello"; then
    echo -e "${GREEN}✓${NC}"
else
    echo -e "${RED}✗${NC}"
    exit 1
fi

# Test notification
echo -n "   Testing notification... "
response=$(curl -s -X POST http://localhost:8000/tools/call \
    -H "Content-Type: application/json" \
    -d '{"agent":"notification-agent","tool":"send_email","params":{"to":"test@example.com","subject":"Test","body":"Test message"}}')

if echo "$response" | grep -q "success"; then
    echo -e "${GREEN}✓${NC}"
else
    echo -e "${RED}✗${NC}"
    exit 1
fi

echo ""
echo "4. Testing graph execution..."

# Simple graph
graph_json='{
  "tasks": [
    {
      "name": "query_users",
      "agent": "db-agent",
      "tool": "query",
      "params": {"table": "users", "id": 123}
    },
    {
      "name": "cache_result",
      "agent": "cache-agent",
      "tool": "set",
      "params": {"key": "user:123", "value": "cached", "ttl": 60},
      "depends_on": ["query_users"]
    }
  ]
}'

response=$(curl -s -X POST http://localhost:8000/execute \
    -H "Content-Type: application/json" \
    -d "$graph_json")

if echo "$response" | grep -q '"success":true'; then
    echo -e "   ${GREEN}✓ Graph execution successful${NC}"
    execution_time=$(echo "$response" | grep -o '"execution_time":[0-9.]*' | cut -d':' -f2)
    echo "   Execution time: ${execution_time}s"
else
    echo -e "   ${RED}✗ Graph execution failed${NC}"
    echo "Response: $response"
    exit 1
fi

echo ""
echo "=========================================="
echo -e "${GREEN}All tests passed!${NC}"
echo "=========================================="
echo ""
echo "The multi-agent framework is working correctly."
echo ""
echo "Try these commands:"
echo "  - View logs: docker compose logs -f"
echo "  - Run examples: python3 examples/simple_workflow.py"
echo "  - API docs: http://localhost:8000/docs"
echo ""

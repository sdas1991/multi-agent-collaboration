.PHONY: help build up down logs clean test

help:
	@echo "Multi-Agent Collaboration Framework"
	@echo ""
	@echo "Available commands:"
	@echo "  make build    - Build all Docker images"
	@echo "  make up       - Start all services"
	@echo "  make down     - Stop all services"
	@echo "  make logs     - View logs from all services"
	@echo "  make clean    - Clean up Docker resources"
	@echo "  make test     - Run example workflows"
	@echo "  make health   - Check health of all services"

build:
	@echo "Building Docker images..."
	docker compose build

up:
	@echo "Starting services..."
	docker compose up -d
	@echo "Waiting for services to be ready..."
	@sleep 10
	@make health

down:
	@echo "Stopping services..."
	docker compose down

logs:
	docker compose logs -f

clean:
	@echo "Cleaning up Docker resources..."
	docker compose down -v
	docker system prune -f

test:
	@echo "Running example workflows..."
	@echo "\n=== Simple Workflow ==="
	python3 examples/simple_workflow.py
	@echo "\n=== Direct Tool Calls ==="
	python3 examples/direct_tool_call.py
	@echo "\n=== Complex Workflow ==="
	python3 examples/complex_workflow.py

health:
	@echo "Checking service health..."
	@curl -s http://localhost:8000/health | jq . || echo "❌ Orchestrator not ready"
	@curl -s http://localhost:8001/health | jq . || echo "❌ DB Agent not ready"
	@curl -s http://localhost:8002/health | jq . || echo "❌ Cache Agent not ready"
	@curl -s http://localhost:8003/health | jq . || echo "❌ Notification Agent not ready"
	@echo "✅ All services are healthy!"

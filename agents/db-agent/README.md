# DB Agent

Kotlin microservice providing database operations via MCP.

## Features

- In-memory H2 database (for demo)
- CRUD operations on multiple tables
- MCP-compliant tool interface
- Type-safe queries using Exposed

## Available Tools

### `query`
Query data from a database table.

**Parameters:**
- `table` (string): Table name (users, products, orders)
- `id` (integer, optional): Record ID to query

**Example:**
```json
{
  "table": "users",
  "id": 123
}
```

### `insert`
Insert a new record.

**Parameters:**
- `table` (string): Table name
- `data` (object): Data to insert

**Example:**
```json
{
  "table": "orders",
  "data": {
    "userId": 123,
    "productId": 1,
    "quantity": 2,
    "total": 1999.98
  }
}
```

### `update`
Update an existing record.

**Parameters:**
- `table` (string): Table name
- `id` (integer): Record ID
- `data` (object): Fields to update

### `delete`
Delete a record.

**Parameters:**
- `table` (string): Table name
- `id` (integer): Record ID

## Database Schema

### Users
- `id`: Integer (PK)
- `name`: String
- `email`: String
- `status`: String

### Products
- `id`: Integer (PK)
- `name`: String
- `price`: Double
- `stock`: Integer

### Orders
- `id`: Integer (PK, auto-increment)
- `userId`: Integer
- `productId`: Integer
- `quantity`: Integer
- `total`: Double

## Development

### Build
```bash
./gradlew build
```

### Run
```bash
./gradlew run
```

### Test
```bash
curl http://localhost:8001/health
```

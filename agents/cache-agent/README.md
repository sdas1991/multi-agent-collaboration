# Cache Agent

Kotlin microservice providing caching operations via MCP.

## Features

- In-memory cache with TTL support
- Thread-safe concurrent operations
- Automatic expiration handling
- MCP-compliant tool interface

## Available Tools

### `get`
Get a value from cache.

**Parameters:**
- `key` (string): Cache key

**Returns:**
```json
{
  "success": true,
  "value": "cached value",
  "found": true
}
```

### `set`
Set a value in cache.

**Parameters:**
- `key` (string): Cache key
- `value` (string): Value to cache
- `ttl` (integer, optional): Time to live in seconds

**Example:**
```json
{
  "key": "user:123",
  "value": "{\"name\": \"John\"}",
  "ttl": 300
}
```

### `delete`
Delete a key from cache.

**Parameters:**
- `key` (string): Cache key to delete

### `exists`
Check if a key exists.

**Parameters:**
- `key` (string): Cache key to check

### `clear`
Clear all cache entries.

### `keys`
List all cache keys.

**Returns:**
```json
{
  "success": true,
  "keys": ["key1", "key2"],
  "count": 2
}
```

### `stats`
Get cache statistics.

**Returns:**
```json
{
  "success": true,
  "size": 42
}
```

## Cache Behavior

- TTL is specified in seconds
- Expired entries are removed on access
- Thread-safe for concurrent operations
- No persistence (in-memory only)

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
curl http://localhost:8002/health
```

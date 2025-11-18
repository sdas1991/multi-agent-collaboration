package com.multiagent.db

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.*
import org.jetbrains.exposed.sql.transactions.transaction
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("DBAgent")

fun main() {
    // Initialize database
    Database.connect("jdbc:h2:mem:test;DB_CLOSE_DELAY=-1", driver = "org.h2.Driver")

    transaction {
        SchemaUtils.create(Users, Products, Orders)

        // Insert sample data
        Users.insert {
            it[id] = 123
            it[name] = "John Doe"
            it[email] = "john@example.com"
            it[status] = "active"
        }

        Products.insert {
            it[id] = 1
            it[name] = "Laptop"
            it[price] = 999.99
            it[stock] = 50
        }
    }

    embeddedServer(Netty, port = 8001, host = "0.0.0.0") {
        configureRouting()
    }.start(wait = true)
}

fun Application.configureRouting() {
    install(ContentNegotiation) {
        json(Json {
            prettyPrint = true
            isLenient = true
            ignoreUnknownKeys = true
        })
    }

    routing {
        get("/") {
            call.respond(mapOf(
                "service" to "db-agent",
                "version" to "1.0.0",
                "status" to "running"
            ))
        }

        get("/health") {
            call.respond(mapOf("status" to "healthy"))
        }

        // MCP endpoints
        post("/mcp/tools/list") {
            val tools = MCPTools.list()
            call.respond(mapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "result" to mapOf("tools" to tools)
            ))
        }

        post("/mcp/tools/call") {
            try {
                val request = call.receive<MCPToolCallRequest>()
                logger.info("Tool call: ${request.params.name}")

                val result = MCPTools.call(request.params.name, request.params.arguments)

                call.respond(mapOf(
                    "jsonrpc" to "2.0",
                    "id" to request.id,
                    "result" to result
                ))
            } catch (e: Exception) {
                logger.error("Tool call failed", e)
                call.respond(
                    HttpStatusCode.InternalServerError,
                    mapOf(
                        "jsonrpc" to "2.0",
                        "id" to 1,
                        "error" to mapOf(
                            "code" to -32603,
                            "message" to e.message
                        )
                    )
                )
            }
        }
    }
}

// Database Tables
object Users : Table("users") {
    val id = integer("id")
    val name = varchar("name", 255)
    val email = varchar("email", 255)
    val status = varchar("status", 50)

    override val primaryKey = PrimaryKey(id)
}

object Products : Table("products") {
    val id = integer("id")
    val name = varchar("name", 255)
    val price = double("price")
    val stock = integer("stock")

    override val primaryKey = PrimaryKey(id)
}

object Orders : Table("orders") {
    val id = integer("id").autoIncrement()
    val userId = integer("user_id")
    val productId = integer("product_id")
    val quantity = integer("quantity")
    val total = double("total")

    override val primaryKey = PrimaryKey(id)
}

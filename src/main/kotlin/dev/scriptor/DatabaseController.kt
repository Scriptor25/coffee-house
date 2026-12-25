package dev.scriptor

import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue

class DatabaseController {

    companion object {
        val local = DatabaseController()
        val shared = DatabaseController()
    }

    private data class Task(
        val block: JdbcTransaction.() -> Any?,
        val result: CompletableFuture<Any?>,
    )

    private val queue = LinkedBlockingQueue<Task>()
    private val localTransaction = ThreadLocal<JdbcTransaction?>()

    fun <T> submit(block: JdbcTransaction.() -> T): Future<T> {
        val result = CompletableFuture<T>()

        when (val transaction = localTransaction.get()) {
            null -> {
                queue.add(Task(block, result as CompletableFuture<Any?>))
            }

            else -> {
                try {
                    result.complete(transaction.run(block))
                } catch (e: Throwable) {
                    result.completeExceptionally(e)
                }
            }
        }

        return result
    }

    fun run(database: Database) {
        while (!Thread.currentThread().isInterrupted) {
            val task = queue.take()

            try {
                val value = transaction(database) {
                    localTransaction.set(this)

                    try {
                        run(task.block)
                    } finally {
                        localTransaction.remove()
                    }
                }

                task.result.complete(value)
            } catch (e: Throwable) {
                task.result.completeExceptionally(e)
            }
        }
    }
}

fun <T> localDb(block: JdbcTransaction.() -> T): T {
    try {
        return DatabaseController.local.submit(block).get()
    } catch (e: ExecutionException) {
        throw e.cause ?: e
    }
}

fun <T> sharedDb(block: JdbcTransaction.() -> T): T {
    try {
        return DatabaseController.shared.submit(block).get()
    } catch (e: ExecutionException) {
        throw e.cause ?: e
    }
}

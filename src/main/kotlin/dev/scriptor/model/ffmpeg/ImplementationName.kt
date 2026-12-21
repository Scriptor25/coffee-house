package dev.scriptor.model.ffmpeg

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ColumnType
import org.jetbrains.exposed.v1.core.Table

class ImplementationNameColumnType : ColumnType<ImplementationName>() {
    override fun sqlType(): String {
        return "TEXT"
    }

    override fun valueFromDB(value: Any): ImplementationName? {
        return when (value) {
            is ImplementationName -> value
            is String -> ImplementationName(value)
            else -> error("unexpected value of type ${value::class}")
        }
    }

    override fun notNullValueToDB(value: ImplementationName): Any {
        return value.toString()
    }
}

fun Table.implementationName(name: String): Column<ImplementationName> =
    registerColumn(name, ImplementationNameColumnType())

@JvmInline
value class ImplementationName(private val value: String) {
    override fun toString(): String = value
}

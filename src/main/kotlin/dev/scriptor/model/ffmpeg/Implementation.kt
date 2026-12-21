package dev.scriptor.model.ffmpeg

import dev.scriptor.json
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.UuidTable
import org.jetbrains.exposed.v1.dao.UuidEntity
import org.jetbrains.exposed.v1.dao.UuidEntityClass
import kotlin.uuid.Uuid

object ImplementationTable : UuidTable("implementation") {
    val name = implementationName("name")
    val direction = enumeration<ImplementationDirection>("direction")

    val codec = reference("codec_id", CodecTable, onDelete = ReferenceOption.CASCADE).nullable()

    val frameLevelMultithreading = bool("frame_level_multithreading")
    val sliceLevelMultithreading = bool("slice_level_multithreading")
    val experimental = bool("experimental")
    val supportDrawHorizontalBand = bool("support_draw_horizontal_band")
    val supportDirectRendering = bool("support_direct_rendering")

    val kind = enumeration<ImplementationKind>("kind")

    val generalCapabilities = json<Set<String>>("general_capabilities").default(emptySet())
    val supportedSampleRates = json<Set<Long>>("supported_sample_rates").default(emptySet())
    val supportedSampleFormats = json<Set<String>>("supported_sample_formats").default(emptySet())
    val supportedChannelLayouts = json<Set<String>>("supported_channel_layouts").default(emptySet())

    init {
        uniqueIndex(name, direction)
    }
}

class Implementation(id: EntityID<Uuid>) : UuidEntity(id) {
    companion object : UuidEntityClass<Implementation>(ImplementationTable)

    var name by ImplementationTable.name
    var direction by ImplementationTable.direction

    var codec by Codec optionalReferencedOn ImplementationTable.codec

    var frameLevelMultithreading by ImplementationTable.frameLevelMultithreading
    var sliceLevelMultithreading by ImplementationTable.sliceLevelMultithreading
    var experimental by ImplementationTable.experimental
    var supportDrawHorizontalBand by ImplementationTable.supportDrawHorizontalBand
    var supportDirectRendering by ImplementationTable.supportDirectRendering

    var kind by ImplementationTable.kind

    var generalCapabilities by ImplementationTable.generalCapabilities

    var supportedSampleRates by ImplementationTable.supportedSampleRates
    var supportedSampleFormats by ImplementationTable.supportedSampleFormats
    var supportedChannelLayouts by ImplementationTable.supportedChannelLayouts

    val devices by Device via ImplementationDeviceTable
    val formats by Format via ImplementationFormatTable

    override fun toString(): String {
        return "Implementation(id=$id, name=$name, codec=${codec?.id}, direction=$direction, frameLevelMultithreading=$frameLevelMultithreading, sliceLevelMultithreading=$sliceLevelMultithreading, experimental=$experimental, supportDrawHorizontalBand=$supportDrawHorizontalBand, supportDirectRendering=$supportDirectRendering, kind=$kind, generalCapabilities=$generalCapabilities, supportedSampleRates=$supportedSampleRates, supportedSampleFormats=$supportedSampleFormats, supportedChannelLayouts=$supportedChannelLayouts)"
    }
}

object ImplementationDeviceTable : Table("implementation_device") {
    val implementation = reference("implementation_id", ImplementationTable, onDelete = ReferenceOption.CASCADE)
    val device = reference("device_id", DeviceTable, onDelete = ReferenceOption.CASCADE)

    override val primaryKey = PrimaryKey(implementation, device)
}

object ImplementationFormatTable : Table("implementation_format") {
    val implementation = reference("implementation_id", ImplementationTable, onDelete = ReferenceOption.CASCADE)
    val format = reference("format_id", FormatTable, onDelete = ReferenceOption.CASCADE)

    override val primaryKey = PrimaryKey(implementation, format)
}

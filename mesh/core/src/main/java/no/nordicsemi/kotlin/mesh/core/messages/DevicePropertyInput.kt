package no.nordicsemi.kotlin.mesh.core.messages

import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.*
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.ACCELERATION_RANGE
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.HUNDRED
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.MAX_CURRENT
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.MAX_VOLTAGE
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.PRECISE_ACCELERATION_RANGE
import no.nordicsemi.kotlin.mesh.core.messages.DevicePropertyCharacteristic.Companion.ZERO
import kotlin.time.Duration.Companion.seconds

/**
 * The kind of value a [PropertyField] accepts.
 *
 * @hideEnumEntryPages
 */
enum class PropertyFieldType {
    /** A number which may have a fraction, such as `100.5`. */
    DECIMAL,

    /** A number without a fraction, such as `3`. */
    WHOLE_NUMBER,

    /** Either `true` or `false`. */
    BOOLEAN,
}

/**
 * One value a user enters to create the characteristic of a Device Property.
 *
 * @property name  Name of the value, for example "Value" or "Sensing duration".
 * @property unit  Unit of the value, or `null` when it has none.
 * @property type  The kind of value.
 * @property range The lowest and highest accepted value, or `null` for a boolean.
 */
data class PropertyField(
    val name: String,
    val unit: String?,
    val type: PropertyFieldType,
    val range: ClosedRange<Decimal>? = null,
)

/**
 * The values to enter to create the characteristic of this property, in the order they are
 * passed to [characteristicOf], or `null` when the characteristic cannot be created from typed
 * values. The raw bytes of such a property are set using [DevicePropertyCharacteristic.Other].
 */
val DeviceProperty.inputFields: List<PropertyField>?
    get() = template()?.spec()?.fields

/**
 * Creates the characteristic of this property from typed values, so that the value does not have
 * to be given as raw bytes. The library encodes it when the message is sent.
 *
 * ```kotlin
 * // Average Input Current of 100 A, averaged over 0 seconds.
 * DeviceProperty.AVERAGE_INPUT_CURRENT.characteristicOf(listOf("100", "0"))
 * ```
 *
 * @param values One value per [inputFields], in the same order. A boolean is `true` or `false`.
 * @return The characteristic, or `null` when the property is not supported by [inputFields], when
 *         the number of values does not match, or when a value is not a number in its range.
 */
fun DeviceProperty.characteristicOf(values: List<String>): DevicePropertyCharacteristic? {
    val spec = template()?.spec() ?: return null
    return if (values.size == spec.fields.size) spec.build(values) else null
}

/**
 * The characteristic of this property decoded from zeroes. Its type tells what the property is
 * made of, which keeps this file consistent with how the property is decoded.
 */
private fun DeviceProperty.template(): DevicePropertyCharacteristic? {
    val length = valueLength ?: return null
    return runCatching { read(data = ByteArray(length), offset = 0, length = length) }.getOrNull()
}

private class Spec(
    val fields: List<PropertyField>,
    val build: (List<String>) -> DevicePropertyCharacteristic?,
)

private const val VALUE = "Value"
private val MAX_SECONDS = "66560641".toDecimal()
private val MAX_24 = Decimal(0xFFFFFE)
private val MAX_16 = Decimal(0xFFFE)

private fun DevicePropertyCharacteristic.spec(): Spec? = when (this) {
    is Bool -> Spec(listOf(PropertyField(VALUE, null, PropertyFieldType.BOOLEAN))) {
        when (it[0].trim().lowercase()) {
            "true" -> Bool(true)
            "false" -> Bool(false)
            else -> null
        }
    }

    is UvIndex -> whole(unit = null, max = Decimal(0xFF)) { UvIndex(it.toInt().toUByte()) }

    is Percentage8 -> decimal("%", ZERO..HUNDRED) { Percentage8(it) }
    is Humidity -> decimal("%", ZERO..HUNDRED) { Humidity(it) }
    is Temperature8 -> decimal("°C", "-64".toDecimal().."63".toDecimal()) { Temperature8(it) }
    is Temperature ->
        decimal("°C", "-273.15".toDecimal().."327.67".toDecimal()) { Temperature(it) }
    is ElectricCurrent -> decimal("A", ZERO..MAX_CURRENT) { ElectricCurrent(it) }
    is Voltage -> decimal("V", ZERO..MAX_VOLTAGE) { Voltage(it) }
    is Illuminance -> decimal("lx", ZERO.."167772.14".toDecimal()) { Illuminance(it) }
    is Power -> decimal("W", ZERO.."1677721.3".toDecimal()) { Power(it) }

    is AverageCurrent -> average("A", ZERO..MAX_CURRENT) { value, time ->
        AverageCurrent(value, time)
    }
    is AverageVoltage -> average("V", ZERO..MAX_VOLTAGE) { value, time ->
        AverageVoltage(value, time)
    }

    is Count16 -> whole(unit = null, max = MAX_16) { Count16(it.toInt().toUShort()) }
    is TimeSecond16 -> whole("s", MAX_16) { TimeSecond16(it.toInt().toUShort()) }
    is Co2Concentration -> whole("ppm", MAX_16) { Co2Concentration(it.toInt().toUShort()) }
    is VocConcentration -> whole("ppb", MAX_16) { VocConcentration(it.toInt().toUShort()) }
    is Rainfall -> whole("mm", Decimal(0xFFFF)) { Rainfall(it.toInt().toUShort()) }
    is PerceivedLightness ->
        whole(unit = null, max = Decimal(0xFFFF)) { PerceivedLightness(it.toInt().toUShort()) }

    is Count24 -> whole(unit = null, max = MAX_24) { Count24(it.toLong().toUInt()) }
    is TimeHour24 -> whole("h", MAX_24) { TimeHour24(it.toLong().toUInt()) }
    is TimeMillisecond24 -> whole("ms", MAX_24) { TimeMillisecond24(it.toLong().toUInt()) }
    is Energy -> whole("kWh", MAX_24) { Energy(it.toLong().toUInt()) }

    is Humidity8 -> decimal("%", ZERO..HUNDRED) { Humidity8(it) }
    is Illuminance16 -> whole("lx", max = Decimal(0xFFFE)) {
        Illuminance16(it.toInt().toUShort())
    }
    is Percentage8Steps ->
        whole(unit = null, max = Decimal(200), min = Decimal.ONE) {
            Percentage8Steps(it.toInt().toUByte())
        }

    is AccelerationDetection ->
        Spec(listOf(PropertyField("Change detected", null, PropertyFieldType.BOOLEAN))) {
            when (it[0].trim().lowercase()) {
                "true" -> AccelerationDetection(true)
                "false" -> AccelerationDetection(false)
                else -> null
            }
        }
    is Acceleration3d -> axes(ACCELERATION_RANGE) { x, y, z -> Acceleration3d(x, y, z) }
    is PreciseAcceleration3d ->
        axes(PRECISE_ACCELERATION_RANGE) { x, y, z -> PreciseAcceleration3d(x, y, z) }

    is TemperatureAndHumidity8 ->
        temperatureAndHumidity("-64".toDecimal().."63".toDecimal()) { t, h ->
            TemperatureAndHumidity8(t, h)
        }
    is TemperatureAndHumidity ->
        temperatureAndHumidity("-273.15".toDecimal().."327.67".toDecimal()) { t, h ->
            TemperatureAndHumidity(t, h)
        }

    is SubSensorWeights -> {
        val steps = Decimal.ONE..Decimal(200)
        val percent = ZERO..HUNDRED
        Spec(
            listOf(PropertyField("Steps", null, PropertyFieldType.WHOLE_NUMBER, steps)) +
                weights.indices.map {
                    PropertyField("Weight ${it + 1}", "%", PropertyFieldType.DECIMAL, percent)
                }
        ) { values ->
            val stepCount = values[0].toWhole(steps)
            val weightValues = values.drop(1).map { it.toDecimal(percent) }
            if (stepCount == null || weightValues.any { it == null }) null
            else SubSensorWeights(stepCount.toInt().toUByte(), weightValues)
        }
    }

    else -> null
}

/** Three accelerations in g, one for each axis. */
private fun axes(
    range: ClosedRange<Decimal>,
    create: (ValidDecimal, ValidDecimal, ValidDecimal) -> DevicePropertyCharacteristic,
) = Spec(
    listOf("X", "Y", "Z").map { PropertyField(it, "g", PropertyFieldType.DECIMAL, range) }
) { values ->
    val axes = values.map { it.toDecimal(range)?.let { value -> ValidDecimal.Valid(value) } }
    if (axes.any { it == null }) null else create(axes[0]!!, axes[1]!!, axes[2]!!)
}

/** A temperature in degrees Celsius and a relative humidity in percent. */
private fun temperatureAndHumidity(
    temperatureRange: ClosedRange<Decimal>,
    create: (Decimal, Decimal) -> DevicePropertyCharacteristic,
) = Spec(
    listOf(
        PropertyField("Temperature", "°C", PropertyFieldType.DECIMAL, temperatureRange),
        PropertyField("Humidity", "%", PropertyFieldType.DECIMAL, ZERO..HUNDRED),
    )
) {
    val temperature = it[0].toDecimal(temperatureRange)
    val humidity = it[1].toDecimal(ZERO..HUNDRED)
    if (temperature == null || humidity == null) null else create(temperature, humidity)
}

private fun decimal(
    unit: String,
    range: ClosedRange<Decimal>,
    create: (Decimal) -> DevicePropertyCharacteristic,
) = Spec(listOf(PropertyField(VALUE, unit, PropertyFieldType.DECIMAL, range))) {
    it[0].toDecimal(range)?.let(create)
}

private fun whole(
    unit: String?,
    max: Decimal,
    min: Decimal = ZERO,
    create: (Decimal) -> DevicePropertyCharacteristic,
): Spec {
    val range = min..max
    return Spec(listOf(PropertyField(VALUE, unit, PropertyFieldType.WHOLE_NUMBER, range))) {
        it[0].toWhole(range)?.let(create)
    }
}

/** A value averaged over a sensing duration, which is given in seconds. */
private fun average(
    unit: String,
    range: ClosedRange<Decimal>,
    create: (Decimal, TimeExponential) -> DevicePropertyCharacteristic,
): Spec {
    val seconds = ZERO..MAX_SECONDS
    return Spec(
        listOf(
            PropertyField(VALUE, unit, PropertyFieldType.DECIMAL, range),
            PropertyField("Sensing duration", "s", PropertyFieldType.DECIMAL, seconds),
        )
    ) {
        val value = it[0].toDecimal(range)
        val duration = it[1].toDecimal(seconds)
        if (value == null || duration == null) null
        else create(value, TimeExponential.interval(duration.toDouble().seconds))
    }
}

private fun String.toDecimal(range: ClosedRange<Decimal>): Decimal? =
    trim().toDecimalOrNull()?.takeIf { it in range }

private fun String.toWhole(range: ClosedRange<Decimal>): Decimal? =
    toDecimal(range)?.takeIf { it.isWhole }

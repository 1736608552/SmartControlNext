package com.smartcontrol.next.data.protocol

/**
 * Mirrors all 14 device types from the original SmartControl_Android_MQTT firmware ecosystem.
 * TC1, DC1, and MOPS have full native smart-socket controls in this MVP.
 */
enum class DeviceType(
    val code: Int,
    val displayName: String,
    val shortName: String,
    val topicSlug: String?,
    val plugCount: Int,
    val supportsPower: Boolean,
    val supportsVoltageCurrent: Boolean,
    val isFullMvp: Boolean
) {
    BUTTON_MATE(0, "按键伴侣", "ButtonMate", "zbuttonmate", 0, false, false, false),
    TC1(1, "zTC1 智能排插", "zTC1", "ztc1", 6, true, false, true),
    DC1(2, "zDC1 智能排插", "zDC1", "zdc1", 4, true, true, true),
    A1(3, "zA1 空气净化器", "zA1", "za1", 0, false, false, false),
    M1(4, "zM1 空气检测仪", "zM1", "zm1", 0, false, false, false),
    S7(5, "zS7/zS7pe 体重秤", "zS7", "zs7", 0, false, false, false),
    CLOCK(6, "zClock 时钟", "zClock", "zclock", 0, false, false, false),
    MOPS(7, "zMOPS 智能插座", "zMOPS", "zmops", 1, false, false, true),
    RGBW(8, "zRGBW 灯", "zRGBW", "zrgbw", 0, false, false, false),
    CLOCK_MATRIX(9, "zClock 点阵时钟", "Matrix", "zclock_matrix", 0, false, false, false),
    KEY51(10, "zKey51 按键", "zKey51", "zkey51", 0, false, false, false),
    C1(11, "zC1 门窗传感器", "zC1", "zc1", 0, false, false, false),
    UART_TO_MQTT(12, "z485toMqtt", "z485", "z485", 0, false, false, false),
    Z86_3KEY(13, "z86_3Key 墙壁开关", "3Key", "z863key", 3, false, false, false),
    UNKNOWN(-1, "未知设备", "Unknown", null, 0, false, false, false);

    fun subscribeTopics(mac: String): List<String> {
        val slug = topicSlug ?: return emptyList()
        val m = mac.lowercase()
        return listOf(
            "device/$slug/$m/state",
            "device/$slug/$m/sensor",
            "device/$slug/$m/availability"
        )
    }

    fun sendTopic(mac: String): String? {
        val slug = topicSlug ?: return null
        return "device/$slug/${mac.lowercase()}/set"
    }

    companion object {
        fun fromCode(code: Int): DeviceType = entries.firstOrNull { it.code == code } ?: UNKNOWN

        val mvpSocketTypes: List<DeviceType> = listOf(TC1, DC1, MOPS)
    }
}

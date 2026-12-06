package com.example.pn532.protocol

/** 常用 PN532 命令字及参数构造，详见数据手册 UM0701-02 第 7 章 */
object Pn532Commands {
    const val GET_FIRMWARE_VERSION: Byte = 0x02
    const val SAM_CONFIGURATION: Byte = 0x14
    const val RF_CONFIGURATION: Byte = 0x32
    const val IN_LIST_PASSIVE_TARGET: Byte = 0x4A
    const val IN_DATA_EXCHANGE: Byte = 0x40
    const val IN_RELEASE: Byte = 0x52

    /** SAMConfiguration：普通模式，超时 50*20ms=1s，不使用 IRQ 引脚 */
    fun samConfigurationNormalMode(): ByteArray = byteArrayOf(0x01, 0x14, 0x01)

    /** InListPassiveTarget：寻找 ISO14443A（Mifare/NTAG 等）卡，106kbps */
    fun inListPassiveTarget106kbpsTypeA(maxTargets: Int = 1): ByteArray =
        byteArrayOf(maxTargets.toByte(), 0x00)

    fun inRelease(targetNumber: Int = 1): ByteArray = byteArrayOf(targetNumber.toByte())

    /** InDataExchange：向目标卡透传卡片命令（Mifare 认证/读/写等），data 为卡片命令本身 */
    fun inDataExchange(targetNumber: Int, data: ByteArray): ByteArray =
        byteArrayOf(targetNumber.toByte()) + data
}

/** Mifare Classic 卡片指令（通过 InDataExchange 透传给卡片） */
object MifareClassicCommands {
    const val AUTH_KEY_A: Byte = 0x60
    const val AUTH_KEY_B: Byte = 0x61
    const val READ: Byte = 0x30
    const val WRITE: Byte = 0xA0.toByte()

    /** 认证：block 为块号，key 为 6 字节密钥，uid 为卡片 UID（4 字节） */
    fun auth(keyType: Byte, block: Int, key: ByteArray, uid: ByteArray): ByteArray {
        require(key.size == 6) { "密钥必须是 6 字节" }
        return byteArrayOf(keyType, block.toByte()) + key + uid
    }

    fun readBlock(block: Int): ByteArray = byteArrayOf(READ, block.toByte())

    fun writeBlock(block: Int, data: ByteArray): ByteArray {
        require(data.size == 16) { "写入数据必须是 16 字节" }
        return byteArrayOf(WRITE, block.toByte()) + data
    }

    /** 常见默认密钥字典，用于逐扇区尝试认证 */
    val COMMON_KEYS: List<ByteArray> = listOf(
        byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
        byteArrayOf(0xA0.toByte(), 0xA1.toByte(), 0xA2.toByte(), 0xA3.toByte(), 0xA4.toByte(), 0xA5.toByte()),
        byteArrayOf(0xD3.toByte(), 0xF7.toByte(), 0xD3.toByte(), 0xF7.toByte(), 0xD3.toByte(), 0xF7.toByte()),
        byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00),
        byteArrayOf(0xB0.toByte(), 0xB1.toByte(), 0xB2.toByte(), 0xB3.toByte(), 0xB4.toByte(), 0xB5.toByte())
    )
}

/** NTAG21x / Mifare Ultralight 指令 */
object UltralightCommands {
    const val READ: Byte = 0x30
    const val WRITE: Byte = 0xA2.toByte() // 每页 4 字节

    fun readPage(page: Int): ByteArray = byteArrayOf(READ, page.toByte())

    fun writePage(page: Int, data: ByteArray): ByteArray {
        require(data.size == 4) { "每页写入数据必须是 4 字节" }
        return byteArrayOf(WRITE, page.toByte()) + data
    }
}

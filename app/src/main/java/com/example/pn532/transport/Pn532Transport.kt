package com.example.pn532.transport

/** 传输层抽象，USB 串口 / 蓝牙透传都实现这个接口，上层协议代码不用改 */
interface Pn532Transport {
    suspend fun connect(): Boolean
    suspend fun write(data: ByteArray)
    /** 读取，直到拿到至少 1 字节或超时；超时返回空数组 */
    suspend fun read(timeoutMs: Int): ByteArray
    fun disconnect()
    val isConnected: Boolean
}

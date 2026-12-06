# PN532 NFC Tool (Android, USB OTG)

通过 USB OTG 连接 PN532（HSU/UART 模式）模块的安卓读写卡工具。当前版本是最小可运行骨架：连接设备、读固件版本、寻卡读 UID。

## 硬件连接

- PN532 模块拨码开关拨到 **HSU（UART）模式**
- PN532 TX/RX 接一块 USB 转串口板（CH340 / CP2102 / FTDI 常见型号）
- USB 转串口板通过 **USB-C OTG 线/转接头**接到手机
- 手机需支持 USB Host（绝大多数安卓机型都支持，HyperOS 机型可能要在「设置 → 更多设置 → OTG」里打开开关）

## 项目结构
```
app/src/main/java/com/example/pn532/
├── MainActivity.kt              最小界面：连接 / 寻卡 / 日志
├── protocol/
│   ├── Pn532Frame.kt             帧编解码
│   ├── Pn532Commands.kt          命令字 + Mifare Classic / Ultralight 卡片指令
│   └── Pn532Protocol.kt          高层封装：连接后直接调用这里的挂起函数
└── transport/
    ├── Pn532Transport.kt         传输层接口
    └── UsbSerialPn532Transport.kt  USB OTG 串口实现
```

## 构建运行

1. 用 **Android Studio（最新稳定版）** 直接打开本文件夹
2. 首次打开会提示同步 Gradle，直接同意；如果提示缺少 Gradle Wrapper jar，点 Android Studio 弹出的 "Fix Gradle Wrapper"/"Upgrade" 按钮即可自动补全（本仓库未附带二进制的 `gradle-wrapper.jar`，只保留了版本配置）
3. 需要 JDK 17（Android Studio 自带）
4. 连好 USB OTG 设备后直接在真机上 Run

minSdk = 26（Android 8.0），因为用的是自适应图标；如果你的测试机更低版本，把 `app/build.gradle.kts` 里的 `minSdk` 调小，并把图标资源换成传统多密度 PNG 即可。

## 上传到 GitHub

```bash
cd pn532-nfc-tool
git init
git add .
git commit -m "init: PN532 USB OTG 骨架"
git branch -M main
git remote add origin <你的仓库地址>
git push -u origin main
```

## 已实现 / 待办

- [x] USB OTG 串口连接、权限请求
- [x] PN532 帧编解码、ACK 校验
- [x] GetFirmwareVersion / SAMConfiguration / InListPassiveTarget / InDataExchange / InRelease
- [x] Mifare Classic 认证/读/写块的封装，含常见默认密钥字典
- [x] NTAG/Ultralight 读写页封装
- [ ] 界面：十六进制查看/编辑、整卡 dump 导入导出
- [ ] Room 数据库存历史 dump
- [ ] 密钥库管理界面
- [ ] 写入 UID 可变卡（复制卡），需按空白卡厂商适配 Magic Card 命令集

## 免责声明

仅限对自己拥有或已获得授权的卡片进行读写操作。

## 协议

MIT，见 `LICENSE`。

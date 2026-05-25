# 国内安卓平台发布兼容性检查清单

## 已完成的适配

### ✅ 基础配置
- [x] `targetSdk = 34` - 满足所有国内平台要求（最低要求 30+）
- [x] `minSdk = 26` - Android 8.0，覆盖 95%+ 设备
- [x] 签名配置框架已添加（需填入实际签名信息）
- [x] 网络安全配置 `network_security_config.xml`
- [x] FileProvider 配置
- [x] 混淆规则优化

### ✅ 权限声明
- [x] INTERNET - 网络权限
- [x] ACCESS_NETWORK_STATE - 网络状态
- [x] ACCESS_WIFI_STATE - WiFi 状态
- [x] POST_NOTIFICATIONS - 通知权限（Android 13+）
- [x] READ_EXTERNAL_STORAGE - 存储读取
- [x] VIBRATE - 振动

### ✅ 合规要求
- [x] 隐私政策弹窗 - 首次启动展示
- [x] 用户协议内容
- [x] 未成年人保护条款

---

## 发布前需要完成的事项

### 1. 应用签名（必须）
```bash
# 生成签名密钥
keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias cardlearn

# 将 release.jks 放到 app/keystore/ 目录
# 修改 app/build.gradle.kts 中的 signingConfigs
```

### 2. 应用图标（必须）
需要提供以下尺寸的图标：
- `mipmap-hdpi` - 72x72px
- `mipmap-xhdpi` - 96x96px
- `mipmap-xxhdpi` - 144x144px
- `mipmap-xxxhdpi` - 192x192px

建议使用 Android Studio 的 Image Asset 工具生成。

### 3. 各平台特殊要求

#### 华为应用市场 (AppGallery)
- [ ] 需要注册华为开发者账号
- [ ] 需要上传 APP ID 和 APP Secret
- [ ] 需要适配 HMS Core（如果使用推送等服务）
- [ ] 需要提供隐私政策 URL

#### 小米应用商店
- [ ] 需要小米开发者账号
- [ ] 需要提供软件著作权证明（个人开发者可选）
- [ ] 需要适配 MIUI 的后台限制

#### OPPO 软件商店
- [ ] 需要 OPPO 开发者账号
- [ ] 需要提供隐私政策 URL
- [ ] 需要适配 ColorOS 的后台管理

#### vivo 应用商店
- [ ] 需要 vivo 开发者账号
- [ ] 需要提供隐私政策 URL
- [ ] 需要适配 OriginOS 的后台限制

#### 应用宝 (腾讯)
- [ ] 需要腾讯开放平台账号
- [ ] 需要提供软件著作权证明
- [ ] 需要适配微信登录（可选）

#### 360 手机助手
- [ ] 需要 360 开发者账号
- [ ] 需要提供隐私政策 URL

#### 百度手机助手
- [ ] 需要百度开发者账号

#### 阿里应用分发（豌豆荚）
- [ ] 需要阿里开发者账号

### 4. 隐私政策 URL
需要在服务器上部署隐私政策页面，并在各平台提交时填写：
```
http://learn.thisforyou.cn/privacy
http://learn.thisforyou.cn/agreement
```

### 5. 应用截图
各平台要求不同尺寸的截图：
- 通常需要 1080x1920 或 1080x2340
- 至少 4-5 张截图
- 需要展示主要功能页面

### 6. 应用描述
准备以下材料：
- 应用名称：考研学习卡片
- 应用简介：面向408计算机考研的学习卡片应用，支持SM-2间隔重复算法、学习统计、复习计划等功能
- 关键词：考研, 408, 计算机, 学习卡片, 间隔重复, SM-2
- 更新日志

---

## 测试检查清单

### 功能测试
- [ ] 登录/注册流程
- [ ] 卡片学习流程
- [ ] 复习计划功能
- [ ] 学习统计显示
- [ ] 评论/笔记功能
- [ ] 反馈提交功能

### 兼容性测试
- [ ] Android 8.0 (API 26) 设备
- [ ] Android 10 (API 29) 设备
- [ ] Android 13 (API 33) 设备
- [ ] Android 14 (API 34) 设备
- [ ] 华为 EMUI 系统
- [ ] 小米 MIUI 系统
- [ ] OPPO ColorOS 系统
- [ ] vivo OriginOS 系统

### 性能测试
- [ ] 冷启动时间 < 2秒
- [ ] 页面切换流畅
- [ ] 内存占用合理
- [ ] 网络请求正常

---

## 构建发布版本

```bash
# 构建 Release APK
./gradlew assembleRelease

# 或构建 AAB（Google Play 要求，国内平台可选）
./gradlew bundleRelease
```

生成的文件位置：
- APK: `app/build/outputs/apk/release/app-release.apk`
- AAB: `app/build/outputs/bundle/release/app-release.aab`

---

## 注意事项

1. **国内平台不支持 AAB 格式**，需要使用 APK 格式发布
2. **部分平台会进行安全扫描**，确保没有敏感 API 调用
3. **64 位支持**：本项目使用纯 Kotlin/Compose，无 native 代码，自动支持 64 位
4. **Target SDK 升级**：Google Play 要求 targetSdk 34，国内平台暂无强制要求
5. **隐私合规**：首次启动必须展示隐私政策，且不能默认勾选同意

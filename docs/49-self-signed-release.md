# 49 · 自签 release APK

## 方案：keystore 跟着仓库走

用户选的是 A（自签）。做法不是把 keystore 塞 CI secrets（无界面环境下配 secret 要手动点后台，也不方便复现），而是：

1. 本地 `keytool` 生成 2048 位 RSA、12000 天有效期的 JKS；
2. 转 base64 存为 `ci/keystore.b64`（纯文本，能进仓库、能 diff）；
3. workflow 里 `base64 -d` 还原成 `$RUNNER_TEMP/signing/release.jks`；
4. gradle 通过 `-PneoStoreFile / -PneoStorePassword / -PneoKeyAlias / -PneoKeyPassword` 注入，`signingConfigs` 里按属性是否存在决定签不签。

因此每次 CI 出来的 release 包签名一致，可以直接覆盖安装升级。

## 代价（必须写清）

- 私钥与口令（`legado-neo-2026`）明文在仓库里，任何拿到仓库的人都能签出同签名的包。个人/自用可接受，要上架应用商店必须换成 secrets 注入；
- 换 key 后旧包无法覆盖安装，只能卸载重装。

## 产物

同一个 artifact `legado-neo-<sha>` 里同时有：

- `app-debug.apk`（包名 `io.legado.neo.debug`，可共存）；
- `app-release.apk`（包名 `io.legado.neo`，已签名、已 R8 混淆）。

## 还没验证

release 第一次带混淆构建能否跑通、装上后 Room 打开是否正常 —— 本次推送后看 CI 结果；若 R8 剔除过多会在运行期暴露，不回归就算通过。

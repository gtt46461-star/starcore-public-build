# STARCORE R34.4 B00 交付与恢复

正式包为 `com.starcore.research.r13`，版本 `577311220`。Android 版本名沿原构建协议标为 `R34.2-B01-2026-12-01-577311220`，内嵌计划身份为 R34.4 B00。应用源码是 `fca1560f941925e306a2a621e71edab0c353e1ea`，源码树 `7023323a476ec239b9d12195fe5bae7c73423521`。签名构建 `46573828511` 与原件发布读回 `46577527979` 各自有独立原件。[发布与下载](https://github.com/gtt46461-star/starcore-public-build/releases/tag/r34.2-B01-fca1560f9419)

APK 读回 29,940,896 字节，SHA-256 `eae8de644abf813991ae46bd84a30ac963a98cdb8dc44207e344c295c7206fc9`。签名证书 SHA-256 `d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7` 与原 211 一致。已核 ZIP CRC、Android 包名、版本、APK 内嵌身份及全部 11 个正式附件。[发布读回](https://github.com/gtt46461-star/starcore-public-build/actions/runs/46577527979/artifacts/15453333081)

同一 APK 在隔离 Android 14 上通过原 211 覆盖安装。读回相同应用 UID 和原有一条数据库身份记录。原夹具在模型、资质、历史和账本校验表中存在空集合，用户设备的实际原行升级尚未观察。[覆盖安装与数据库原件](b00-public-220-apk-readback.json)

原按钮已产生两个独立诊断 ZIP 和一个 RAW ZIP，均经系统保存并核对 URI 实际读回、完整清单和语义回执。另一个独立应用已通过 Android 分享面板接收并读取单 ZIP。被取消的作业停在 `BACKUP`，进入 `CANCELLED` 且无发布索引。原 5GB 库的耗时、五次连续诊断和正在执行的检查或 ZIP 写入中断由 B01 验收。[原签名导出工程原件](https://github.com/gtt46461-star/starcore-public-build/releases/download/r34.2-B01-fca1560f9419/engineering-originals.zip)

## 恢复

- 源码 ZIP 含 27,652 个经 Git 核对的成员。Git bundle 已在空仓库验证并恢复到所列源码提交及树。恢复工程时使用新目录，先核发布 SHA 再展开或抓取。[附件字节清单](b00-public-220-all-assets.json)
- 运行回退采用保数据的前向修复。以可恢复的生产源码及已通过版本为起点，撤销经定位发生回归的改动，通过原版本事务分配高于已发布与已安装值的新版本。沿原签名流程，并在隔离数据副本上先验证覆盖安装、原行和报告读回。
- 现场的模型、资格、失败原件及真实账本需要设备或等价受控数据副本才能验证。保留故障 APK 身份、状态和报告原件，作为前向修复与回归验收的输入。

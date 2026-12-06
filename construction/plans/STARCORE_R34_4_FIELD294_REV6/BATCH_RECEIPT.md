# 逐批收据与失败处置

每一批分别交付本批代码、签名 APK、工程原件和前序签收。原工程测试及发布原件继续按原格式写入。W01 在已有回执旁加一层薄索引，使用下列字段引用旧原件。各批从普通应用入口采集，按系统权限可使用工程设备、外置隔离数据源和签名构建。保留工程、294 真机与施工后手机这三个数据域。

| 内容 | 索引记录与读回 |
|---|---|
| 发行身份 | `identity={wave,source,apk,signer,version}`。source 为施工源码提交，apk 与 signer 是实测 SHA-256，version 是 Android versionCode。`apk={path,sha256}` 指向实际包。W01 的 previous.source 用本方案审计基线 296，另存实际开工 HEAD 与基线之间的差异。W02 起 previous 带上一批 source、receiptSha256。 |
| 本批卡 | cards 每行有 id、producer、consumer、negative。三项均为 {path,sha256}，指向 UTF-8 JSON 观测记录。记录含 identity、id、kind、entry（实际方法）、run、objectKey、raw={path,sha256}。生产者必须记录 outcome=ACCEPTED，独立消费者必须记录 outcome=READ_BACK。两端各存 valueHash，表示同一业务对象规范化后的摘要；须同场景、同键同值、两端实际读回。拒绝例另存 outcome=REJECTED、非空 reason 与独立原件。 |
| 保全 | preservation 的 before_export、after_export、user_saved_zip、repeat_export、upgrade_readback 各指向包含 identity、kind、result、raw 的结果。before_export 的 identity 标记本批验收工作，raw 内标记实际旧版本身份，按 [保全规程](PRESERVATION.md) 独立对比原件。用户另存的 ZIP 要有真实提供程序的重开、CRC 和成员摘要，不能复用应用缓存路径。 |
| 现场状态 | fieldStatus=AWAITING_NEW_REPORT 或 SEPARATE_FIELD_EVIDENCE。后者须另附原始用户报告、定义及观察窗。没有自然未来和手机长时窗时继续可签工程交付，现场栏保持待证。 |

每份 JSON 原件内引用的 raw 与索引里的所有路径均相对本批收据目录。施工方应按 W01 至当前批的顺序保留并验证各批原件，上一批收据旁的 APK 和各观察原件应仍可访问。先用下面第一条指令自测工具，再验证实际施工收据。第二、三条演示 W01 和 W02。

```sh
python3 -B tools/test_batch_receipt.py
python3 tools/check_batch_receipt.py /work/W01/receipt.json
python3 tools/check_batch_receipt.py /work/W02/receipt.json --previous /work/W01/receipt.json
```

自检在临时目录使用 2 个合成正例及 16 个反例，包括缺卡、重复卡、串键、重复读者、复用同一原件、字节被替换、错误 SHA、前批来源/字节不符、前批自身缺卡、漏传前批、失败受理、读回失败、反例被放行、路径越界及报告退化。已打包目录默认使用包内真实卡表，也可用 --plan 指定含 audit/repair_cards.json 的方案目录。自检仅测试校验器。

实际收据校验逐字节核当前和直接前批的原件，校验卡号全集、原签名摘要声明、版本和跨读写对象关联，成功结果为 RECEIPT_INTEGRITY_AND_JOINS_OK。W03 起不中断先前逐批验证；单独验证 W03 时不会自动寻找 W01 的原件。还须独立复跑卡内正常入口、核对原始 SQL/时间戳与截图、用 Android 验签工具核实际 signer、在普通消费方重开结果；自行填报的 PASS、同名方法、合成样本均不能证明真实自然质量。

出现回归，记录最早断开的对象、来源版本、最后正常的生产者及首个失败的消费者；本批保留失败 APK 和原始失败。修正该批，重跑该卡、受影响上下游和全套报告保全。上批结果若在当前构建失效，把上批对应卡加入回归集合并重新验证后再签当前批。当前未签的 APK 保留为诊断交付，不能用作下一批已通过基线。用户设备遇故障走保数据的同签名更高版本修复。已上线数据迁移须通过新旧数据双读及断电恢复验证，严禁清库制造通过。

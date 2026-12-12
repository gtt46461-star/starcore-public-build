# 独立复核与证据范围

在 Linux 下保留 REV10 到 REV21 十二个同级目录，进入 REV21。使用 Python 3.12、Git 和完整 JDK 21，确保 java 与 javac 可用，不开 Python 的 -O。所有路径用绝对路径，原件和日志放在方案目录以外。输入包含受控原件，交付包不附手机原包、签名或 APK。

|输入或预期结果|校验值|
|---|---|
|方案仓库中旧报告所在提交|850cca8100e404f0871d794d5a035bab82856e7e|
|应用分支 296 提交|3d1743718be7905fd700856f6a336e26afe9f7c9|
|294 原始外包 SHA-256|48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264|
|Android 36 android.jar SHA-256|d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a|
|修订 20 隔离树|e4753ca48a9fd1971557de4211a6081e97617387|
|修订 21 隔离树|094b54033125450fdc7379dbe14f6c1a23bc697d|
|candidate21.patch SHA-256|6ddccce6740c5fa2822491e4f378f012a6b4603c20ce0ca0487334ae9d93991b|
|隔离候选训练规则 SHA-256|6c96472fc1a1e0793b7d1a83d100775c46a5b8a193f1a57c25b443168eb87fe6|

## 第一层　离线核账

~~~bash
set -euo pipefail
python3 -B tools/verify21.py
python3 -B tools/wave21.py work W07
~~~

检查文件清单、看板逐字重建、前版离线验收、十批工单及 1504 个原验收键、31 张卡。逐条复算跨报守恒、同轨与亲子方向、唯一边、精确尾概率、两种实验的组别、权重开关和数值一致性。见[拒绝的 38 个受控变化](audit/review.json)。这只复核随包数据及关系。需要结合固定的 Git 提交或独立取得的 ZIP 摘要验证来源。输出 vm 为 false 时不表示已重跑算法。

## 第二层　用原件重做

PLAN_REPO 指向含上表历史提交和原件对象的方案仓库。若为浅克隆，先补取该提交和缺失对象。BASE296 是上述应用提交的独立干净工作树，允许 Git 建立临时工作树，不能指向修改后的应用。REPORT294 是外包文件，ANDROID_JAR 是上表文件。原件只读，临时目录需留足原件解包和两棵工作树的空间。

~~~bash
git -C "$PLAN_REPO" cat-file -e '850cca8100e404f0871d794d5a035bab82856e7e^{commit}'
git -C "$BASE296" status --porcelain
python3 -B tools/verify21.py --source "$BASE296" --report "$REPORT294" --android "$ANDROID_JAR" --plan-repo "$PLAN_REPO" --vm
~~~

- 从仓库取 7 份原报，与 294 分开核验。执行 legacy、controls、compare、gen、consumer、slice。加 --vm 才额外重跑 replay 与 lab，逐个对比保存的 JSON。历史回放使用真实 Java 运算方法与主机适配，耗时较长。每份原件的路径、摘要见[原件索引](audit/originals.json)。
- 全量应用 candidate21.patch，对照先应用修订 20，再应用 gen/gen.patch、consumer/consumer.patch、consumer/score.patch、patch/identity.patch。两边都从同一 296 起步，禁止对一棵树既用全量又用分步。相对 296 有 62 个变化文件，相对上版有 10 个。核训练规则和文件前后摘要，重新运行原身份检查、十组原回归及 335 处重定位。见[差异身份](patch/identity.json)、[逐项位置](audit/anchors.json)。
- 传入上表 Android 桩库才额外执行主机编译和受限查询验证。受审范围为 1412 个生产 Java、2 个生成源、4 个类型替身、66 个 XML、262 个资源名、4992 个类文件。保留编译器警告。此过程没有用真实资源打包、DEX、签名或真机进程。[编译范围](audit/compile.json)和[查询结果](audit/trace.json)须与实际输出相同。
- 报告反测另外覆盖 9 组同源冲突、4 组支持度边界及非空正例。新 wave21 的报告入口要读回两次导出和五份保全材料。离线拒绝反例不等于新版本整套签收。没有新原件时不得将旧 294 重命名为本批原件。

## 第三层　核对真实施工

按[执行顺序](EXECUTE.md)从绑定提交开始。每批对照真实工程做版本迁移、旧库回归、故障前后对照、签发和端上读回。新材料必须是真实新版本，重放需落在对应数据截止与模型身份。对未知、采集失败、真空、明确失败、通过分别记账。任何一层受阻都要列出缺件和受影响判断。即使主机全部通过，输出的 device 和 release 也应均为 false。

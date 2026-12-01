# 新220报告原包

本目录以10个原字节分片保存用户上传ZIP，未改写、未重压缩。总字节19,650,830；SHA256 `adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf`。

使用本计划 `tools/restore_report.py --output /外部目录/report220.zip`，逐片和总SHA都正确才原子写入。再用 `tools/audit_report.py` 验外层、内层、manifest及56个载荷。已存在不同文件绝不覆盖。

原包是DIAGNOSTIC请求，明确不含5.4GB SQLite、安装APK及模型/训练二进制；这些缺失原件没有因分片还原而被补出。源码中的快照尺寸不能当作包内实际数据库。

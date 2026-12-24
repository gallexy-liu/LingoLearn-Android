# 词途 LingoLearn · Android 1.1.0

一个独立实现的原生 Android 离线背单词应用，功能参考 LingoLearn-iOS 的记忆卡片和 SM-2 学习流程，不使用其源代码或标识资源。

## 功能
- 高中英语：2,123 词（从高考标签 3,677 词中排除同时有中考标签的 1,554 词）；GRE：6,590 词（从 7,504 词中排除 ECDICT 全英语语料词频排名前 5,000 的 914 词）。词库分别记录进度，重叠词在不同词库独立学习。
- 按词频优先的新词学习，10 词一组；点击翻面，左滑不认识、右滑认识、上滑收藏，也支持按键。学习结果即时保存。
- SM-2 风格的间隔复习计划（1 日、6 日、后续随难度调整）；失败后翌日复习。
- 英汉释义、词典音标、英/美式系统 TTS、自动播放；翻面后展示英文例句，可单独朗读。
- 选择题、看义拼词、听力、混合练习，可设题量与每题倒计时，错题重练。
- 词库搜索、收藏夹、单词详情、增删编辑单词/音标/释义/例句（本机保存）、每日目标、连续学习、近 7 日统计和学习里程碑。
- 浅色 / 深色 / 系统外观，单独重置当前词库进度（保留收藏）。
- 不需要注册、API Key 或互联网权限。英语 TTS 需要手机上已有英语语言包，安装包中不含音频。例句来自 Tatoeba 和 WordNet，已收录 8,184/8,713 个条目（高中 2,117/2,123，GRE 6,067/6,590）；未匹配到的 529 个条目不虚构例句，可自行补充。

## 安装
Android 6.0（API 23）及以上。在 Android 手机上打开 `LingoLearn-1.1.0.apk`，根据系统提示允许本次来自相应应用的安装。此为测试签名版本，不是 Google Play 商店发行版。

## 构建
Android Studio：解压后打开此目录，使用 Android SDK 35、JDK 17 和 Gradle 8.9（AGP 8.7.3）。同步项目后在 Build > Build APK(s) 构建。也可在配置好 Gradle 后运行 `gradle :app:assembleDebug`。
另提供不依赖 Gradle 的构建脚本（JRE + ECJ + Android SDK build-tools）：
```bash
ANDROID_JAR=/path/to/platforms/android-35/android.jar \
BUILD_TOOLS=/path/to/build-tools/35.0.0 \
ECJ_JAR=/path/to/ecj-3.38.0.jar \
tools/build_apk.sh
```
脚本生成测试签名 APK。源码包不包含签名私钥，若后续自行构建，请用同一自有签名维护升级；不同签名 APK 不可直接覆盖已安装版本。

## 测试
```bash
python3 tests/test_vocab.py
mkdir -p /tmp/lingo-review-tests
javac -d /tmp/lingo-review-tests app/src/main/java/com/gallexy/lingolearn/Review.java tests/ReviewTest.java
java -cp /tmp/lingo-review-tests ReviewTest
```
词库测试检查数量、去重、非空释义、字段、例句归属与覆盖率。算法测试检查连续记忆、错误复习和难度下限。

## 数据来源
- [ECDICT](https://github.com/skywind3000/ECDICT) 的 `ecdict.csv`，按 gk/gre 标签筛选，高中排除 zk 标签，GRE 排除 frq 字段大于 0 且小于等于 5000 的条目。frq=0（缺失）保留，不能断言这些条目均是低频词。按 frq（缺失时用 bnc，均缺失时排在最后）排序。保留 MIT 授权原文于 `app/src/main/assets/ECDICT-LICENSE.txt`。高考与 GRE 标签是词典编制者分类，不代表任何官方题库、指定教材版本或考试完整范围。
- 例句来源：[Tatoeba](https://tatoeba.org/en/downloads) 英文 detailed TSV，逐句保留贡献者和句号，许可 [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/)；[Princeton WordNet 3.0](https://wordnet.princeton.edu/download/current-version)，保留版权与许可原文 `app/src/main/assets/WORDNET-LICENSE.txt`。从语料中选取包含目标词或 ECDICT 认可词形变化的短句，例句未逐条人工审校。
- 复现：下载 ECDICT CSV、Tatoeba 英文 detailed TSV 的 bz2 包与 WordNet 3.0 zip，执行 `python3 tools/prepare_vocab.py /path/to/ecdict.csv --tatoeba /path/to/eng_sentences_detailed.tsv.bz2 --wordnet /path/to/wordnet.zip --gre-mode global`。源语料更新时结果可能变化；本仓库内置 JSON 为本版快照。
- 功能参考：[LingoLearn-iOS](https://github.com/win4r/LingoLearn-iOS)。

## 当前范围
暂未实现同步/云备份、每日通知、可视化热力图、复杂卡片翻转动画、导入自定义词库。安装后请先尝试两个词库、学习/复习、练习、例句朗读和词库编辑。未进行真机测试；版本 1.1.0 与 1.0.0 的签名证书相同，理论上可覆盖升级，但尚未验证实际升级及持久化。

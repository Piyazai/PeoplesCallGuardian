# 第三方组件与许可

本项目以 **GPL-3.0** 发布（见根目录 `LICENSE`）。原因：应用内打包了 GPL-3.0 的号段归属地数据文件。

## 随应用分发

| 组件 | 用途 | 许可 | 来源 |
| --- | --- | --- | --- |
| phonedata（`phone.dat`） | 手机号段归属地数据，版本 2302，497,191 条 | GPL-3.0 | https://github.com/xluohome/phonedata |
| libphonenumber 9.0.46 | 号码格式解析、国家/地区判定、有效性校验 | Apache-2.0 | https://github.com/google/libphonenumber |

`phone.dat` 位于 `app/src/main/assets/phone.dat`，其上游许可全文见 `third_party/phonedata/LICENSE`，
上游说明见 `third_party/phonedata/README.md`，格式参考实现见 `third_party/phonedata/phonedata.go`。

## 仅构建期依赖（不随应用分发）

| 组件 | 用途 | 许可 |
| --- | --- | --- |
| AndroidX Core / Activity / Lifecycle | 基础库 | Apache-2.0 |
| Jetpack Compose（UI、Material3） | 界面 | Apache-2.0 |
| Kotlin 标准库与编译器 | 语言运行时 | Apache-2.0 |
| Android Gradle Plugin、Gradle | 构建 | Apache-2.0 |
| JUnit 4 | 单元测试 | EPL-1.0 |

## 数据说明

- 号段归属地反映的是号码的**原始分配地**，不等于机主当前所在地；携号转网不改变归属地。
- 上游数据最后更新于 2023 年 02 月，之后新增的号段可能查不到。查不到时应用按「号段库查不到」的兜底动作处理，默认放行。
- 上游对数据准确性不作保证，使用前请自行校对。

## 数据更新

- 应用内：设置界面「号段数据」可以手动导入新的 `phone.dat`。应用不联网，文件由使用者自行获取；导入的文件只写入应用私有目录，不随应用分发。
- 仓库内：维护者用 `tools/update-phonedata.ps1`（Windows）或 `tools/update-phonedata.sh`（Linux / macOS）从上游下载最新数据，覆盖 `app/src/main/assets/phone.dat`，并同步本文件与 `README.md` 里的版本文本。
- 更新内置数据后请运行单元测试，并复查与具体归属地相关的断言。

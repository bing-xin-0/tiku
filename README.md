# 题库刷题（tiku）

一个纯本地的 Android 刷题 App。支持多题库切换、顺序答题、随机组卷考试，答题进度本地保存。

**本仓库只包含答题引擎，不附带任何题库内容。** 题库需要你自备，格式见下文。

## 功能

- **多题库**：`assets` 目录下每个 `.json` 就是一个题库，App 内可随时切换，文件名即题库名
- **顺序答题**：逐题作答，提交后立即显示对错与解析；题目目录用颜色标记答题状态（绿=对、红=错、灰=待人工对照），点编号可跳转
- **错题本**：做错的单选/多选/判断题自动收录，可单独刷（填空、简答不自动判分，不计入）
- **筛选**：按题型过滤，或「只看错题」；筛选后的范围独立记忆进度
- **考试抽考**：按题型分别指定抽取数量随机组卷，可前后翻页修改，交卷后自动判分（客观题）并高亮每题结果
- **搜索**：题号精确搜索与题干模糊搜索，结果卡片化，点击直接进入该题作答
- **夜间模式与字号**：跟随系统 / 浅色 / 深色三档，字号小 / 标准 / 大三档
- **进度保存**：答题历史按题库隔离存储，切换题库互不干扰

支持的题型：单选题、多选题、判断题、填空题、简答题。

## 环境要求

| 项 | 版本 |
|---|---|
| Gradle | 9.6.0（wrapper 自带） |
| AGP | 9.4.0 |
| JDK | 25（`gradle/gradle-daemon-jvm.properties` 指定，Gradle 会自动下载） |
| compileSdk / targetSdk | 37 |
| minSdk | 24 |

## 构建

```bash
./gradlew :app:assembleDebug      # 产物在 app/build/outputs/apk/debug/
./gradlew :app:assembleRelease    # 产物在 app/build/outputs/apk/release/
```

用 Android Studio 打开根目录直接运行也可以。

> **路径注意**：AGP 拒绝含中文等非 ASCII 字符的项目路径。`gradle.properties` 里加了 `android.overridePathCheck=true` 来绕过，但建议还是把工程放在纯英文路径下。

## 添加题库

1. 准备一个 **UTF-8 编码**的 JSON 数组文件，格式见下节
2. 放到 `app/src/main/assets/` 下，**文件名就是题库名**（`my_bank.json` → App 里显示 `my_bank`）
3. 重新构建安装，在首页点「题库」即可切换

可直接复制 [`templates/question-bank.example.json`](templates/question-bank.example.json) 改名使用，它包含全部五种题型和一个带图示例。

> 模板没有放进 `assets/` 是有意为之：`assets` 根目录下**所有** `.json` 都会被识别成题库，模板放进去会变成一个全是示例题的题库。

## 题库格式

一个题库就是一个 JSON 数组，每个元素是一道题：

```json
{
  "number": "1",
  "type": "(单选题)",
  "title": "下列哪个选项是正确答案？",
  "options": ["A. 选项一", "B. 选项二", "C. 选项三", "D. 选项四"],
  "right_answer": "B",
  "explain": "解析文字，提交后显示。",
  "imgs": []
}
```

### 字段说明

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `number` | string | 是 | 题号。同一题库内需唯一，答题历史和目录都按它索引 |
| `type` | string | 是 | 题型头，显示在题干上方。形如 `(单选题)`，也可带来源：`(单选题, 第一章)` |
| `title` | string | 是 | 题干 |
| `options` | string[] | 视题型 | 选项，每项以 `A. ` 这类字母开头；主观题填空数组 |
| `right_answer` | string | 是 | 见下表 |
| `explain` | string | 否 | 解析，答题提交后显示 |
| `imgs` | string[] | 否 | 配图路径，相对 `assets`，如 `images/fig1.png` |

### 各题型规则

| 题型 | `options` | `right_answer` | 自动判分 |
|---|---|---|---|
| 单选题 | 4 项，以 `A. ` `B. ` … 开头 | 单个大写字母，如 `"B"` | ✅ 字母一致 |
| 多选题 | 4 项以上 | 字母串，如 `"ABD"`，顺序无关 | ✅ 选项集合完全一致 |
| 判断题 | `["对", "错"]` | `"对"` 或 `"错"` | ✅ |
| 填空题 | `[]` | 参考答案文本 | ❌ 人工对照 |
| 简答题 | `[]` | 参考答案文本 | ❌ 人工对照 |

**关于判断题**：推荐就用 `["对","错"]` + `"对"/"错"`。App 也兼容 `["A. 对","B. 错"]` + `"A"/"B"`，以及 `√/×`、`正确/错误` 等写法，判分时会自动归一。

**关于 `type`**：必须以上面五个题型词之一开头，否则会被归类为「未知」并按主观题处理（只显示输入框、不判分）。`(单选题, 第一章)` 这种带后缀的写法是允许的，后缀会原样显示。

### 配图

把图片放到 `app/src/main/assets/images/` 下，题目里写相对路径：

```json
"imgs": ["images/fig1.png"]
```

支持 PNG / JPG。一张题可以配多张图，按数组顺序竖排显示。加载时会按需降采样，大图不会撑爆内存。没有配图就留空数组。

## 目录结构

```
app/src/main/
├── assets/                     题库（运行时枚举根目录下所有 .json）
│   └── images/                 题目配图
├── java/com/example/tiku/
│   ├── MainActivity.java       首页：搜索 + 入口 + 显示设置
│   ├── BankSelectActivity.java 题库切换
│   ├── QuizActivity.java       顺序答题（筛选、错题本、题目目录）
│   ├── ExamActivity.java       随机组卷考试
│   ├── QuestionBank.java       assets 题库枚举 / 当前题库 / 加载
│   ├── QuizHistory.java        答题历史（按题库隔离持久化）
│   ├── QuizUtil.java           判分逻辑
│   ├── JsonUtil.java           题库 JSON 解析
│   ├── RichText.java           解析文本的 Markdown/LaTeX 轻量渲染
│   ├── ImageUtil.java          配图加载
│   ├── Settings.java           夜间模式与字号设置
│   ├── TikuApp.java            Application：启动时应用夜间模式
│   └── Question.java           题目模型
└── res/
    ├── layout/                 界面与弹窗布局
    └── values-night/           夜间模式配色
templates/
└── question-bank.example.json  题库格式模板
```

## 说明

- 本仓库不包含题库。`assets` 下没有题库时，首页会提示去添加。
- 题库内容的来源与版权由使用者自行负责。请勿将他人教材、题库平台的题目用于公开传播。
- 包名 `com.example.tiku` 是占位值，正式发布前建议改成自己的域名反写。

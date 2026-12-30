package com.privnote.app.core.data

data class NoteTemplate(
    val id: String,
    val name: String,
    val description: String,
    val title: String,
    val body: String,
)

object NoteTemplates {
    val builtIn: List<NoteTemplate> = listOf(
        NoteTemplate(
            id = "meeting",
            name = "会议纪要",
            description = "参会人、议题、结论与待办",
            title = "会议纪要",
            body = listOf(
                "# 会议纪要",
                "",
                "- 时间：",
                "- 参会人：",
                "",
                "## 议题",
                "",
                "## 结论",
                "",
                "## 待办",
                "- [ ] ",
            ).joinToString("\n"),
        ),
        NoteTemplate(
            id = "weekly",
            name = "周报",
            description = "本周完成、下周计划与风险",
            title = "周报",
            body = listOf(
                "# 周报",
                "",
                "## 本周完成",
                "- ",
                "",
                "## 下周计划",
                "- ",
                "",
                "## 问题与风险",
                "- ",
            ).joinToString("\n"),
        ),
        NoteTemplate(
            id = "reading",
            name = "读书笔记",
            description = "书名、要点摘录与个人思考",
            title = "读书笔记",
            body = listOf(
                "# 读书笔记",
                "",
                "- 书名：",
                "- 作者：",
                "",
                "## 核心要点",
                "- ",
                "",
                "## 摘录",
                "> ",
                "",
                "## 我的思考",
                "",
            ).joinToString("\n"),
        ),
        NoteTemplate(
            id = "diary",
            name = "日记",
            description = "今日记录与小结",
            title = "日记",
            body = listOf(
                "# 日记",
                "",
                "## 今天做了什么",
                "- ",
                "",
                "## 感受与思考",
                "",
                "## 明天",
                "- [ ] ",
            ).joinToString("\n"),
        ),
    )
}

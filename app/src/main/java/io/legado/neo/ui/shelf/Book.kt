package io.legado.neo.ui.shelf

import io.legado.neo.data.BookEntity

/** 界面层书籍模型，与数据库实体解耦。 */
data class Book(
    val id: Long,
    val title: String,
    val author: String,
    val group: String,
    val progress: Int,
    val startColor: String,
    val endColor: String,
    val intro: String,
    val chapterCount: Int,
    val lastChapter: Int = 0,
    val coverUrl: String = "",
    val sourceName: String = "",
    val bookUrl: String = "",
    val updatedAt: Long = 0
)

fun BookEntity.toBook(): Book = Book(
    id = id,
    title = title,
    author = author,
    group = groupName,
    progress = progress,
    startColor = startColor,
    endColor = endColor,
    intro = intro,
    chapterCount = chapterCount,
    lastChapter = lastChapter,
    coverUrl = coverUrl,
    sourceName = sourceName,
    bookUrl = bookUrl,
    updatedAt = updatedAt
)

/** 过渡期示例数据，仅用于首次启动向 Room 播种子；接入完整书源库后删除。 */
object SampleBooks {

    val chapters: List<String> = listOf(
        "第一章 雨停之后",
        "第二章 门槛上的册子",
        "第三章 第三个人",
        "第四章 旧钟楼",
        "第五章 空白的一页",
        "第六章 灯下有影",
        "第七章 谁在数雨",
        "第八章 长街尽头",
        "第九章 名字",
        "第十章 归途",
        "第十一章 未寄出的信",
        "第十二章 天亮之前"
    )

    val all: List<Book> = listOf(
        Book(
            0, "雾锁长街", "沈砚", "悬疑", 42, "#4B6A5C", "#1D2F28",
            "子夜雨停，长街尽头那扇门第一次打开。\n\n一本受潮的册子、一段被抹去的旧案、一个不该出现在名单上的名字——十年之后，所有线索重新汇到这条街上。",
            12
        ),
        Book(
            1, "星陨纪年", "白露行舟", "科幻", 86, "#C08A5A", "#5C3A24",
            "当第七颗卫星坠落，人类终于读懂了那段来自四光年外的信号：它不是问候，是一份倒计时。",
            24
        ),
        Book(
            2, "归墟手记", "陆时襄", "玄幻", 18, "#6F89AD", "#26344B",
            "归墟之下没有海，只有被时间泡烂的旧梦。少年背着一柄不会出鞘的剑，走进去找他的师父。",
            18
        ),
        Book(
            3, "第七次日落", "江停", "悬疑", 63, "#A87B8C", "#4A2F42",
            "小镇每天日落七次。前六次是错觉，第七次，有人真的消失了。",
            15
        ),
        Book(
            4, "河神旧事", "陈拾", "志怪", 29, "#8F8F5C", "#3B4526",
            "河每年要收一个人。那年轮到我家，我爹把我推上了船。",
            9
        ),
        Book(
            5, "山海拾遗", "顾青梧", "志怪", 71, "#5B9490", "#1F3C41",
            "山海之间，多的是没被写进书里的东西。有人负责记下来，有人负责让它们消失。",
            21
        ),
        Book(
            6, "长夜将明", "苏未", "科幻", 0, "#7A6FA8", "#2C2549",
            "极夜第七年，灯塔最后一次亮起。值守的人只剩一个，和一本写满名字的登记簿。",
            6
        ),
        Book(
            7, "春山可望", "林间", "完结", 100, "#8FA06B", "#3D4A2A",
            "她在春山脚下开了一间旧书店，等一个说会回来的人。等了三年，等来一场雨。",
            12
        )
    )

    fun chapterText(chapterIndex: Int): String {
        val paragraphs = listOf(
            "雨停在子夜。长街的石板还浸着水，灯影被拉得很长，一直铺到巷子尽头那扇半掩的木门前。",
            "他站在檐下数了很久的雨滴，直到肩膀彻底湿透，才听见门里传来极轻的一声响动，像有人在挪动一把旧椅子。",
            "「你来得比约定的晚了三刻。」门后的人没有点灯，声音贴着黑暗浮过来，听不出情绪。",
            "他没有回答，只把怀里那本边角卷起的册子放在门槛上。纸页受潮，墨迹晕开，像一片化在宣纸上的夜。",
            "「看完这个，你就该知道我为什么必须来。」",
            "风从巷口灌进来，吹得门轴吱呀作响。远处有狗吠了半声，又被什么按住了嗓子。",
            "册子被翻开时，铜锁扣发出细响。光从缝里漏出来，照亮两双同样疲惫的眼睛。",
            "那一刻他们都明白，有些事一旦开始，就再没有回头的路可走了。"
        )
        val builder = StringBuilder()
        builder.append(chapters.getOrElse(chapterIndex) { "第${chapterIndex + 1}章" }).append("\n\n")
        repeat(3) {
            paragraphs.forEach { builder.append(it).append("\n\n") }
        }
        return builder.toString().trim()
    }
}

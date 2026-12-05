package io.legado.neo.ui.shelf

/** 首屏用的本地示例数据；接入 Room 后整体删除。 */
data class Book(
    val title: String,
    val author: String,
    val group: String,
    val progress: Int,
    val startColor: String,
    val endColor: String
)

object SampleBooks {

    val all: List<Book> = listOf(
        Book("雾锁长街", "沈砚", "悬疑", 42, "#4B6A5C", "#1D2F28"),
        Book("星陨纪年", "白露行舟", "科幻", 86, "#C08A5A", "#5C3A24"),
        Book("归墟手记", "陆时襄", "玄幻", 18, "#6F89AD", "#26344B"),
        Book("第七次日落", "江停", "悬疑", 63, "#A87B8C", "#4A2F42"),
        Book("河神旧事", "陈拾", "志怪", 29, "#8F8F5C", "#3B4526"),
        Book("山海拾遗", "顾青梧", "志怪", 71, "#5B9490", "#1F3C41"),
        Book("长夜将明", "苏未", "科幻", 0, "#7A6FA8", "#2C2549"),
        Book("春山可望", "林间", "完结", 100, "#8FA06B", "#3D4A2A")
    )

    fun byGroup(group: String?): List<Book> =
        if (group.isNullOrEmpty() || group == "全部") all else all.filter { it.group == group }
}

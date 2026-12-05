package io.legado.neo.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.legado.neo.data.source.BookSource

@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val url: String,
    val name: String,
    val groupName: String,
    val searchUrl: String,
    val searchListRule: String,
    val searchNameRule: String,
    val searchAuthorRule: String,
    val searchUrlRule: String,
    val searchCoverRule: String,
    val tocListRule: String,
    val tocTitleRule: String,
    val tocUrlRule: String,
    val contentRule: String,
    val infoIntroRule: String = "",
    val infoCoverRule: String = "",
    val charset: String = "",
    val header: String = "",
    val enabled: Boolean = true,
    val exploreUrl: String = "",
    val exploreListRule: String = "",
    val exploreNameRule: String = "",
    val exploreAuthorRule: String = "",
    val exploreUrlRule: String = "",
    val exploreCoverRule: String = ""
)

fun SourceEntity.toSource(): BookSource = BookSource(
    name = name,
    baseUrl = url,
    searchUrl = searchUrl,
    searchListRule = searchListRule,
    searchNameRule = searchNameRule,
    searchAuthorRule = searchAuthorRule,
    searchUrlRule = searchUrlRule,
    searchCoverRule = searchCoverRule,
    tocListRule = tocListRule,
    tocTitleRule = tocTitleRule,
    tocUrlRule = tocUrlRule,
    contentRule = contentRule,
    infoIntroRule = infoIntroRule,
    infoCoverRule = infoCoverRule,
    charset = charset,
    header = header,
    group = groupName,
    exploreUrl = exploreUrl,
    exploreListRule = exploreListRule,
    exploreNameRule = exploreNameRule,
    exploreAuthorRule = exploreAuthorRule,
    exploreUrlRule = exploreUrlRule,
    exploreCoverRule = exploreCoverRule
)

fun BookSource.toEntity(enabled: Boolean = true): SourceEntity = SourceEntity(
    url = baseUrl.trimEnd('/'),
    name = name,
    groupName = group,
    searchUrl = searchUrl,
    searchListRule = searchListRule,
    searchNameRule = searchNameRule,
    searchAuthorRule = searchAuthorRule,
    searchUrlRule = searchUrlRule,
    searchCoverRule = searchCoverRule,
    tocListRule = tocListRule,
    tocTitleRule = tocTitleRule,
    tocUrlRule = tocUrlRule,
    contentRule = contentRule,
    infoIntroRule = infoIntroRule,
    infoCoverRule = infoCoverRule,
    charset = charset,
    header = header,
    enabled = enabled,
    exploreUrl = exploreUrl,
    exploreListRule = exploreListRule,
    exploreNameRule = exploreNameRule,
    exploreAuthorRule = exploreAuthorRule,
    exploreUrlRule = exploreUrlRule,
    exploreCoverRule = exploreCoverRule
)

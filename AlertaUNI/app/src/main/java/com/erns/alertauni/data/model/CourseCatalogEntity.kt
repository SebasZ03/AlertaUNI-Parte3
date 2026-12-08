package com.erns.alertauni.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class CourseCatalogEntity(
    @SerialName("course_catalog_id") val id:String,
    @SerialName("course_code") val code: String,
    @SerialName("course_name") val name: String
)

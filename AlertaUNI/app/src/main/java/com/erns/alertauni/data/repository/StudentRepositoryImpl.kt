package com.erns.alertauni.data.repository

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.erns.alertauni.data.model.CourseInvite
import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CourseCatalogRequest
import com.erns.alertauni.data.model.CourseEnrollRequest
import com.erns.alertauni.data.model.CourseEnrollResponse
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.remote.StudentDataSource
import javax.inject.Inject

class StudentRepositoryImpl@Inject constructor(
    private val client: SupabaseClient,
    private val studentDataSource: StudentDataSource
): StudentRepository {
    override suspend fun invite(course: String, action: String): CourseInvite {
        return client.postgrest.rpc("course_invite", buildJsonObject {
            put("p_course", course)
            put("p_action", action)
        }).decodeAs<CourseInvite>()
    }
    override suspend fun getStudentEnrollment(): Result<List<StudentEnrollment>> {
        return try {
            val success = studentDataSource.callStudentEnrollmentEndpoint()
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun findCourse(classCode: ClassCodeRequest): Result<StudentEnrollment> {
        return try {
            val success = studentDataSource.callFindCourseEndpoint(classCode)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun courseEnroll(courseEnrollRequest: CourseEnrollRequest): Result<CourseEnrollResponse> {
        return try {
            val success = studentDataSource.callCourseEnrollEndpoint(courseEnrollRequest)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun courseStudent(courseCatalogRequest: CourseCatalogRequest): Result<List<StudentEntity>> {
        return try {
            val success = studentDataSource.callCourseStudentEndpoint(courseCatalogRequest)
            Result.success(success.data)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

}
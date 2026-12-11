package com.erns.alertauni.wall

import com.erns.alertauni.data.local.LocalPendingPost
import com.erns.alertauni.data.local.PendingPostSource
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.ClassCodeRequest
import com.erns.alertauni.data.model.CourseCatalogRequest
import com.erns.alertauni.data.model.CourseEnrollRequest
import com.erns.alertauni.data.model.CourseEnrollResponse
import com.erns.alertauni.data.model.PostAddResponse
import com.erns.alertauni.data.model.PostChangeRecord
import com.erns.alertauni.data.model.PostEntity
import com.erns.alertauni.data.model.PostRequest
import com.erns.alertauni.data.model.StudentEnrollment
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.data.remote.PostNotAvailableException
import com.erns.alertauni.data.remote.PostRealtimeEvent
import com.erns.alertauni.data.remote.PostRealtimeSource
import com.erns.alertauni.data.repository.PostRepository
import com.erns.alertauni.data.repository.StudentRepository
import com.erns.alertauni.data.session.ActiveUserSource
import com.erns.alertauni.security.SessionUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

val PROFESSOR = SessionUser("11111111-1111-1111-1111-111111111111", "doc@unsa.edu.pe", "PROFESSOR", "Docente Uno")
val STUDENT = SessionUser("22222222-2222-2222-2222-222222222222", "est@unsa.edu.pe", "STUDENT", "Estudiante Dos")
val OTHER_STUDENT = "33333333-3333-3333-3333-333333333333"

fun post(
    id: Long,
    published: String = "2026-12-09T10:00:00.000000Z",
    count: Int = 0,
    requestId: String = "req-$id",
    isPrivate: Boolean = false,
    receiver: String? = null,
    course: String = "C1"
) = PostEntity(
    id = id, authorName = "Docente Uno", authorType = 1, courseCode = "IDNP", courseName = "Ing. Plataformas",
    title = "Anuncio $id", content = "Contenido $id", allowComments = true, countComments = count,
    isPrivate = isPrivate, date = published, receiverPrivate = receiver, requestId = requestId,
    courseCatalogId = course, authorId = PROFESSOR.id, createdAt = published
)

fun record(
    id: Long,
    createdAt: String = "2026-12-09 12:00:00.000000+00",
    count: Int = 0,
    requestId: String = "req-$id"
) = PostChangeRecord(
    post_id = id, request_id = requestId, course_catalog_id = "C1", author_id = PROFESSOR.id,
    title = "Anuncio $id", content = "Contenido $id", is_private = false, allow_comments = true,
    created_at = createdAt, comment_count = count
)

class FakeActiveUser(initial: SessionUser?) : ActiveUserSource {
    val state = MutableStateFlow(initial)
    override val user: Flow<SessionUser?> = state
}

class FakeRealtime : PostRealtimeSource {
    val events = MutableSharedFlow<Pair<String, PostRealtimeEvent>>(extraBufferCapacity = 64)
    var activeSubscriptions = 0
    val subscribedUsers = mutableListOf<String>()

    override fun events(userId: String): Flow<PostRealtimeEvent> = flow {
        activeSubscriptions++
        subscribedUsers += userId
        try {
            events.collect { (user, event) -> if (user == userId) emit(event) }
        } finally {
            activeSubscriptions--
        }
    }

    suspend fun send(userId: String, event: PostRealtimeEvent) = events.emit(userId to event)
}

class FakePostRepository : PostRepository {
    override suspend fun managePost(id: Long, action: String) = error("Not used")
    var snapshot: Result<List<PostEntity>> = Result.success(emptyList())
    /** Si no es nulo, getPosts espera a que se complete (para simular eventos concurrentes). */
    var gate: CompletableDeferred<Unit>? = null
    val details = mutableMapOf<Long, PostEntity>()
    var detailFailure: Throwable? = null
    var getPostsCalls = 0
    var detailGate: CompletableDeferred<Unit>? = null
    val detailCalls = mutableListOf<Long>()

    override suspend fun getPosts(): Result<List<PostEntity>> {
        getPostsCalls++
        gate?.await()
        return snapshot
    }

    override suspend fun getPostDetail(postId: Long): Result<PostEntity> {
        detailCalls += postId
        detailGate?.await()
        detailFailure?.let { return Result.failure(it) }
        return details[postId]?.let { Result.success(it) } ?: Result.failure(PostNotAvailableException(postId))
    }

    override suspend fun sendPost(postRequest: PostRequest): Result<PostAddResponse> = error("no usado")
    override suspend fun getCourseCatalog(): Result<List<CatalogCourseEntity>> = Result.success(emptyList())
}

class FakeStudentRepository : StudentRepository {
    override suspend fun invite(course: String, action: String): com.erns.alertauni.data.model.CourseInvite = error("Not used")
    var enrollment: Result<List<StudentEnrollment>> = Result.success(emptyList())
    val students = mutableMapOf<String, List<StudentEntity>>()
    var enrollmentCalls = 0

    override suspend fun getStudentEnrollment(): Result<List<StudentEnrollment>> {
        enrollmentCalls++
        return enrollment
    }
    override suspend fun courseStudent(courseCatalogRequest: CourseCatalogRequest): Result<List<StudentEntity>> =
        Result.success(students[courseCatalogRequest.courseCatalogId].orEmpty())
    override suspend fun findCourse(classCode: ClassCodeRequest): Result<StudentEnrollment> = error("no usado")
    override suspend fun courseEnroll(courseEnrollRequest: CourseEnrollRequest): Result<CourseEnrollResponse> = error("no usado")
}

class FakePending : PendingPostSource {
    val pending = MutableStateFlow<List<LocalPendingPost>>(emptyList())
    override fun observePending(ownerId: String): Flow<List<LocalPendingPost>> =
        pending.map { list -> list.filter { it.ownerId == ownerId } }
}

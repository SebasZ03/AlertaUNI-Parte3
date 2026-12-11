package com.erns.alertauni

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.erns.alertauni.data.model.CatalogCourseEntity
import com.erns.alertauni.data.model.StudentEntity
import com.erns.alertauni.screen.post.AddPostDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PublicationTest {
    @get:Rule val ui = createComposeRule()
    private var sent: List<Any?>? = null
    private val courses = listOf(CatalogCourseEntity("a","A","Curso A"), CatalogCourseEntity("b","B","Curso B"))
    private fun setup() {
        ui.setContent {
            AddPostDialog(
                onDismiss = {},
                onClickNewPost = { c,t,b,p,r,a -> sent = listOf(c,t,b,p,r,a) },
                catalogCourses = courses,
                students = listOf(StudentEntity("a","s1","1","Ana","Uno","a@example.com"),
                    StudentEntity("b","s2","2","Eva","Dos","b@example.com")),
                onCourseSelected = {}, draft = null, onDraftChanged = { _,_,_,_,_,_ -> }
            )
        }
        ui.onNodeWithText("Revisar").assertIsNotEnabled()
        pick("coursePicker", "Curso A")
        ui.onNodeWithTag("postTitle").performScrollTo().performTextInput(" Aviso ")
        ui.onNodeWithTag("postContent").performScrollTo().performTextInput(" Texto ")
    }

    private fun pick(tag: String, name: String) {
        ui.onNodeWithTag(tag).performScrollTo().performClick()
        ui.onNodeWithText(name).performClick()
    }

    @Test fun publicWithoutComments() {
        setup()
        ui.onNodeWithText("Revisar").assertIsNotEnabled()
        ui.onNodeWithText("Público").performScrollTo().performClick()
        ui.onNodeWithTag("allowComments").performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText("Revisar").performClick()
        ui.runOnIdle { assertEquals(null, sent) }
        ui.onNodeWithText("Publicar").performClick()
        ui.runOnIdle { assertEquals(listOf("a","Aviso","Texto",false,null,false), sent) }
    }

    @Test fun privateRequiresCurrentCourseRecipient() {
        setup()
        ui.onNodeWithText("Privado").performScrollTo().performClick()
        ui.onNodeWithText("Revisar").assertIsNotEnabled()
        pick("recipientPicker","Ana Uno")
        ui.onNodeWithText("Revisar").assertIsEnabled()
        pick("coursePicker","Curso B")
        ui.onNodeWithText("Revisar").assertIsNotEnabled()
        ui.onNodeWithTag("recipientPicker").performScrollTo().performClick()
        ui.onNodeWithText("Ana Uno").assertDoesNotExist()
        ui.onNodeWithText("Nombre o código").performTextInput("2")
        ui.onNodeWithText("Eva Dos").performClick()
        ui.onNodeWithText("Revisar").performClick()
        ui.runOnIdle { assertEquals(null, sent) }
        ui.onNodeWithText("Publicar").performClick()
        ui.runOnIdle { assertEquals(listOf("b","Aviso","Texto",true,"s2",true), sent) }
    }

    @Test fun switchingToPublicClearsRecipient() {
        setup()
        ui.onNodeWithText("Privado").performScrollTo().performClick()
        pick("recipientPicker","Ana Uno")
        ui.onNodeWithText("Público").performScrollTo().performClick()
        ui.onNodeWithText("Revisar").performClick()
        ui.runOnIdle { assertEquals(null, sent) }
        ui.onNodeWithText("Publicar").performClick()
        ui.runOnIdle { assertEquals(listOf("a","Aviso","Texto",false,null,true), sent) }
    }
}

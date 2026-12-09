package com.cursorforandroid.ui.voice

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test

/** The plan a call dials on when the account's mint carries none: the desktop's own, filled in for this call. */
class LocalVoicePlanTest {

    @Test
    fun `the plan names the agent, keeps its description, and leaves no placeholder behind`() {
        val plan = LocalVoicePlan.build(languageTag = null, agentName = "Grok Build")
        assertThat(plan.instructions).contains("You are Grok Build, on a live phone call with the person you work for.")
        assertThat(plan.instructions).contains("Description: ${LocalVoicePlan.Description}")
        assertThat(plan.instructions)
            .contains("Invent the line from the description above, not a live task you guessed.")
        assertThat(plan.instructions).doesNotContain("{")
        assertThat(plan.instructions).doesNotContain("Speak and listen in")
        assertThat(plan.greeting).startsWith("Open the call in one short spoken line.")
        assertThat(plan.greeting).endsWith("You are Grok Build. Do not introduce yourself.")
    }

    @Test
    fun `a chosen language is spoken into the instructions and the greeting`() {
        val plan = LocalVoicePlan.build(languageTag = "de")
        assertThat(plan.instructions).contains("\nSpeak and listen in German.\n")
        assertThat(plan.greeting).endsWith("Speak and listen in German.")
    }

    @Test
    fun `send_task takes a request, and the other tools take nothing`() {
        val tools = LocalVoicePlan.tools().map { it.jsonObject }
        val send = tools.first()
        assertThat(send["name"]!!.jsonPrimitive.content).isEqualTo("send_task")
        val parameters = send["parameters"]!!.jsonObject
        assertThat(parameters["required"]!!.jsonArray.single().jsonPrimitive.content).isEqualTo("request")
        assertThat(parameters["properties"]!!.jsonObject.keys).containsExactly("request")
        tools.drop(1).forEach { assertThat(it["parameters"]!!.jsonObject["properties"]!!.jsonObject).isEmpty() }
        tools.forEach { assertThat(it["description"]!!.jsonPrimitive.content).isNotEmpty() }
    }
}

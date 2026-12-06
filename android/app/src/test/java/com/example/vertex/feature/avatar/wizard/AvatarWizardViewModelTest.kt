package com.example.vertex.feature.avatar.wizard

import com.example.vertex.domain.model.ApiError
import com.example.vertex.domain.model.ApiResult
import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.BodyType
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.repository.DraftSource
import com.example.vertex.domain.repository.RestorableDraft
import com.example.vertex.domain.validation.GeneralField
import com.example.vertex.domain.validation.Issue
import com.example.vertex.testutil.FakeDraftRepository
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.FakeSpecRepository
import com.example.vertex.testutil.MainDispatcherRule
import com.example.vertex.testutil.TEST_SESSION
import com.example.vertex.testutil.TEST_USER
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AvatarWizardViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val specRepo = FakeSpecRepository()
    private val draftRepo = FakeDraftRepository()
    private val session = FakeSessionStorage().apply { state.value = TEST_SESSION }

    private fun vm() = AvatarWizardViewModel(specRepo, draftRepo, session, language = "uk")

    private fun TestScope.pass(ms: Long) { advanceTimeBy(ms); runCurrent() }

    private fun AvatarWizardViewModel.fillStep2and3() {
        onMeasurementChange("chest_circumference", 100.0)
        onMeasurementChange("waist_circumference", 80.0)
        onMeasurementChange("hip_circumference", 98.0)
    }

    @Test fun `loads the spec and prefills step 1 from the profile gender`() {
        val vm = vm()
        val s = vm.state.value
        assertEquals(WizardPhase.READY, s.phase)
        assertEquals(25, s.spec!!.fields.size)
        assertEquals(Gender.MALE, s.draft.gender)
        assertEquals(178.0, s.draft.heightCm!!, 0.0)
        assertEquals(1, s.step)
        assertNull(s.restorePrompt)
    }

    @Test fun `female profile gets female defaults`() {
        session.state.value = TEST_SESSION.copy(user = TEST_USER.copy(gender = "female"))
        val s = vm().state.value
        assertEquals(Gender.FEMALE, s.draft.gender)
        assertEquals(165.0, s.draft.heightCm!!, 0.0)
    }

    @Test fun `spec failure shows the error and retry recovers`() {
        specRepo.result = ApiResult.Failure(ApiError.NetworkUnavailable)
        val vm = vm()
        assertEquals(WizardPhase.FAILED, vm.state.value.phase)
        assertEquals(ApiError.NetworkUnavailable, vm.state.value.loadError)

        specRepo.result = ApiResult.Success(com.example.vertex.testutil.loadSpec())
        vm.onRetryLoad()
        assertEquals(WizardPhase.READY, vm.state.value.phase)
        assertNull(vm.state.value.loadError)
    }

    @Test fun `no session means unauthorized`() {
        session.state.value = null
        val s = vm().state.value
        assertEquals(WizardPhase.FAILED, s.phase)
        assertEquals(ApiError.Unauthorized, s.loadError)
    }

    private val saved = AvatarDraft(
        gender = Gender.FEMALE, age = 31, heightCm = 170.0, weightKg = 62.0,
        measurements = mapOf("chest_circumference" to 90.0), currentStep = 2, updatedAtMillis = 123,
    )

    @Test fun `a found draft raises the restore prompt without applying it`() {
        draftRepo.restorable = RestorableDraft(saved, DraftSource.LOCAL)
        val s = vm().state.value
        assertEquals(saved, s.restorePrompt!!.draft)
        assertEquals(178.0, s.draft.heightCm!!, 0.0)
    }

    @Test fun `accepting restores the draft and its step`() {
        draftRepo.restorable = RestorableDraft(saved, DraftSource.LOCAL)
        val vm = vm()
        vm.onRestoreAccept()
        val s = vm.state.value
        assertNull(s.restorePrompt)
        assertEquals(2, s.step)
        assertEquals(31, s.draft.age)
        assertTrue("chest_circumference" in s.touched)
    }

    @Test fun `accepting a draft without gender takes it from the profile`() {
        draftRepo.restorable = RestorableDraft(saved.copy(gender = null), DraftSource.REMOTE)
        val vm = vm()
        vm.onRestoreAccept()
        assertEquals(Gender.MALE, vm.state.value.draft.gender)
    }

    @Test fun `declining discards the draft everywhere and keeps the defaults`() {
        draftRepo.restorable = RestorableDraft(saved, DraftSource.LOCAL)
        val vm = vm()
        vm.onRestoreDecline()
        assertNull(vm.state.value.restorePrompt)
        assertEquals(listOf(TEST_USER.id), draftRepo.discarded)
        assertEquals(178.0, vm.state.value.draft.heightCm!!, 0.0)
    }

    @Test fun `edits update the draft and mark fields as touched`() {
        val vm = vm()
        vm.onHeightChange(190.0); vm.onWeightChange(88.5); vm.onAgeChange(33.0)
        vm.onBodyTypeSelect(BodyType.ENDOMORPH)
        vm.onMeasurementChange("chest_circumference", 101.5)
        val s = vm.state.value
        assertEquals(190.0, s.draft.heightCm!!, 0.0)
        assertEquals(88.5, s.draft.weightKg!!, 0.0)
        assertEquals(33, s.draft.age)
        assertEquals(BodyType.ENDOMORPH, s.draft.bodyType)
        assertEquals(101.5, s.draft.measurements["chest_circumference"]!!, 0.0)
        assertTrue(s.touched.containsAll(listOf(GeneralField.HEIGHT, GeneralField.WEIGHT, GeneralField.AGE, "chest_circumference")))
    }

    @Test fun `clearing a measurement removes it from the draft`() {
        val vm = vm()
        vm.onMeasurementChange("waist_circumference", 80.0)
        vm.onMeasurementChange("waist_circumference", null)
        assertFalse("waist_circumference" in vm.state.value.draft.measurements)
    }

    @Test fun `step 1 is valid with the defaults and invalid with an out-of-range value`() {
        val vm = vm()
        assertTrue(vm.state.value.canProceed(1))
        vm.onHeightChange(300.0)
        val s = vm.state.value
        assertFalse(s.canProceed(1))
        assertTrue(s.visibleIssues(1)[GeneralField.HEIGHT] is Issue.OutOfRange)
    }

    @Test fun `empty required fields block the step but are not shown as errors until needed`() {
        val s = vm().state.value
        assertFalse(s.canProceed(2))
        assertTrue(s.visibleIssues(2).isEmpty())
        assertEquals(listOf("chest_circumference", "waist_circumference"), s.missingRequired(2))
        assertEquals(listOf("hip_circumference"), s.missingRequired(3))
    }

    @Test fun `errors appear only for fields the user touched`() {
        val vm = vm()
        vm.onMeasurementChange("chest_circumference", 10.0)
        val visible = vm.state.value.visibleIssues(2)
        assertEquals(setOf("chest_circumference"), visible.keys)
    }

    @Test fun `a cleared general field is reported as required, a cleared measurement is not`() {
        val vm = vm()
        vm.onHeightChange(null)
        assertEquals(Issue.Required, vm.state.value.visibleIssues(1)[GeneralField.HEIGHT])
        assertFalse(vm.state.value.canProceed(1))

        vm.onMeasurementChange("chest_circumference", 100.0)
        vm.onMeasurementChange("chest_circumference", null)
        assertTrue(vm.state.value.visibleIssues(2).isEmpty())
    }

    @Test fun `next moves forward and saves immediately`() = runTest {
        val vm = vm()
        vm.onNext()
        assertEquals(2, vm.state.value.step)
        assertEquals(2, draftRepo.savedLocal.last().currentStep)
        assertEquals(2, draftRepo.syncedRemote.last().currentStep)
    }

    @Test fun `next on an invalid step stays and highlights the problems`() {
        val vm = vm()
        vm.onNext()
        vm.onNext()
        assertEquals(2, vm.state.value.step)
        assertTrue(vm.state.value.touched.containsAll(listOf("chest_circumference", "waist_circumference")))
    }

    @Test fun `back returns one step, and is a no-op on step 1`() {
        val vm = vm()
        vm.onBack()
        assertEquals(1, vm.state.value.step)
        vm.onNext(); vm.onBack()
        assertEquals(1, vm.state.value.step)
    }

    @Test fun `walks through steps 1 to 4 and stops at the photo step until a photo exists`() {
        val vm = vm()
        vm.onNext()
        vm.fillStep2and3()
        vm.onNext()
        vm.onNext()
        assertEquals(4, vm.state.value.step)
        assertFalse(vm.state.value.canProceed(4))
        vm.onNext()
        assertEquals(4, vm.state.value.step)
    }

    @Test fun `advanced section and help sheet state`() {
        val vm = vm()
        vm.onToggleAdvanced(2)
        assertTrue(2 in vm.state.value.advancedOpen)
        vm.onToggleAdvanced(2)
        assertFalse(2 in vm.state.value.advancedOpen)
        vm.onShowHelp("chest_circumference")
        assertEquals("chest_circumference", vm.state.value.helpFieldKey)
        vm.onDismissHelp()
        assertNull(vm.state.value.helpFieldKey)
    }

    @Test fun `nothing is saved before the user edits anything`() = runTest {
        val vm = vm()
        pass(10_000)
        assertTrue(draftRepo.savedLocal.isEmpty())
        assertTrue(draftRepo.syncedRemote.isEmpty())
        vm.flush()
        assertTrue(draftRepo.savedLocal.isEmpty())
    }

    @Test fun `accepting a draft does not rewrite it`() = runTest {
        draftRepo.restorable = RestorableDraft(saved, DraftSource.LOCAL)
        val vm = vm()
        vm.onRestoreAccept()
        pass(10_000)
        assertTrue(draftRepo.savedLocal.isEmpty())
    }

    @Test fun `local save is debounced and remote sync follows later`() = runTest {
        val vm = vm()
        vm.onHeightChange(181.0)
        pass(300)
        assertTrue(draftRepo.savedLocal.isEmpty())
        pass(200)
        assertEquals(1, draftRepo.savedLocal.size)
        assertTrue(draftRepo.syncedRemote.isEmpty())
        pass(3_000)
        assertEquals(1, draftRepo.syncedRemote.size)
        assertEquals(181.0, draftRepo.syncedRemote.single().heightCm!!, 0.0)
    }

    @Test fun `a burst of edits produces one save with the final value`() = runTest {
        val vm = vm()
        listOf(180.0, 181.0, 182.0, 183.0).forEach { vm.onHeightChange(it); pass(100) }
        pass(1_000)
        assertEquals(1, draftRepo.savedLocal.size)
        assertEquals(183.0, draftRepo.savedLocal.single().heightCm!!, 0.0)
    }

    @Test fun `flush saves right away after an edit`() = runTest {
        val vm = vm()
        vm.onWeightChange(70.0)
        vm.flush()
        assertEquals(70.0, draftRepo.savedLocal.last().weightKg!!, 0.0)
        assertEquals(70.0, draftRepo.syncedRemote.last().weightKg!!, 0.0)
    }
}

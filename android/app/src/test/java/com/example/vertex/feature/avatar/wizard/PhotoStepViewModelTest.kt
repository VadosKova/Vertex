package com.example.vertex.feature.avatar.wizard

import com.example.vertex.domain.model.AvatarDraft
import com.example.vertex.domain.model.Gender
import com.example.vertex.domain.model.PhotoIssue
import com.example.vertex.domain.model.PhotoKind
import com.example.vertex.domain.model.PhotoPrepareResult
import com.example.vertex.domain.model.PhotoSlot
import com.example.vertex.domain.repository.DraftSource
import com.example.vertex.domain.repository.RestorableDraft
import com.example.vertex.testutil.FakeDraftRepository
import com.example.vertex.testutil.FakePhotoProcessor
import com.example.vertex.testutil.FakeSessionStorage
import com.example.vertex.testutil.FakeSpecRepository
import com.example.vertex.testutil.MainDispatcherRule
import com.example.vertex.testutil.TEST_SESSION
import kotlinx.coroutines.CompletableDeferred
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
class PhotoStepViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val draftRepo = FakeDraftRepository()
    private val processor = FakePhotoProcessor()
    private val session = FakeSessionStorage().apply { state.value = TEST_SESSION }

    private fun vm() = AvatarWizardViewModel(
        FakeSpecRepository(), draftRepo, session, language = "uk", photoProcessor = processor,
    )

    private fun TestScope.pass(ms: Long) { advanceTimeBy(ms); runCurrent() }

    @Test fun `an accepted photo fills the slot and the draft, and unlocks step 4`() {
        val vm = vm()
        assertFalse(vm.state.value.canProceed(4))
        vm.onPhotoSelected(PhotoKind.FRONT, "content://media/front")
        val s = vm.state.value
        assertEquals(PhotoSlot.Accepted("/photos/front.jpg"), s.photoSlots[PhotoKind.FRONT])
        assertEquals("/photos/front.jpg", s.draft.photoPaths[PhotoKind.FRONT])
        assertTrue(s.canProceed(4))
    }

    @Test fun `while checking, the slot is processing and generation is locked`() {
        val gate = CompletableDeferred<PhotoPrepareResult>()
        processor.next = { _, _ -> gate.await() }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://a")
        assertEquals(PhotoSlot.Processing, vm.state.value.photoSlots[PhotoKind.FRONT])
        assertFalse(vm.state.value.canProceed(4))

        gate.complete(PhotoPrepareResult.Accepted("/p.jpg", 1000, 1000))
        assertEquals(PhotoSlot.Accepted("/p.jpg"), vm.state.value.photoSlots[PhotoKind.FRONT])
    }

    @Test fun `a second pick for the same slot while processing is ignored`() {
        val gate = CompletableDeferred<PhotoPrepareResult>()
        processor.next = { _, _ -> gate.await() }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://a")
        vm.onPhotoSelected(PhotoKind.FRONT, "content://b")
        assertEquals(1, processor.prepared.size)
    }

    @Test fun `a rejected photo shows reasons, stays out of the draft and blocks step 4`() {
        processor.next = { _, _ -> PhotoPrepareResult.Rejected(setOf(PhotoIssue.BLURRY, PhotoIssue.TOO_DARK), "/preview.jpg") }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://bad")
        val s = vm.state.value
        assertEquals(PhotoSlot.Rejected(setOf(PhotoIssue.BLURRY, PhotoIssue.TOO_DARK), "/preview.jpg"), s.photoSlots[PhotoKind.FRONT])
        assertNull(s.draft.photoPaths[PhotoKind.FRONT])
        assertFalse(s.canProceed(4))
    }

    @Test fun `retaking after a rejection can succeed`() {
        var attempt = 0
        processor.next = { _, _ ->
            if (attempt++ == 0) PhotoPrepareResult.Rejected(setOf(PhotoIssue.BLURRY), null)
            else PhotoPrepareResult.Accepted("/good.jpg", 1000, 1000)
        }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://1")
        vm.onPhotoSelected(PhotoKind.FRONT, "content://2")
        assertTrue(vm.state.value.canProceed(4))
        assertEquals(PhotoSlot.Accepted("/good.jpg"), vm.state.value.photoSlots[PhotoKind.FRONT])
    }

    @Test fun `replacing an accepted photo deletes the old file`() {
        var n = 0
        processor.next = { _, _ -> PhotoPrepareResult.Accepted("/p${n++}.jpg", 1000, 1000) }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://1")
        vm.onPhotoSelected(PhotoKind.FRONT, "content://2")
        assertEquals("/p1.jpg", vm.state.value.draft.photoPaths[PhotoKind.FRONT])
        assertEquals(listOf("/p0.jpg"), processor.deleted)
    }

    @Test fun `a rejected replacement also discards the previous photo so the screen and draft agree`() {
        var first = true
        processor.next = { _, _ ->
            if (first) { first = false; PhotoPrepareResult.Accepted("/old.jpg", 1000, 1000) }
            else PhotoPrepareResult.Rejected(setOf(PhotoIssue.TOO_BRIGHT), null)
        }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://1")
        vm.onPhotoSelected(PhotoKind.FRONT, "content://2")
        assertNull(vm.state.value.draft.photoPaths[PhotoKind.FRONT])
        assertEquals(listOf("/old.jpg"), processor.deleted)
    }

    @Test fun `removing a photo clears slot and draft and deletes the file`() {
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.PROFILE_LEFT, "content://left")
        vm.onPhotoRemove(PhotoKind.PROFILE_LEFT)
        assertNull(vm.state.value.photoSlots[PhotoKind.PROFILE_LEFT])
        assertNull(vm.state.value.draft.photoPaths[PhotoKind.PROFILE_LEFT])
        assertEquals(listOf("/photos/left.jpg"), processor.deleted)
    }

    @Test fun `removing a rejected photo deletes its preview`() {
        processor.next = { _, _ -> PhotoPrepareResult.Rejected(setOf(PhotoIssue.TOO_SMALL), "/prev.jpg") }
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://x")
        vm.onPhotoRemove(PhotoKind.FRONT)
        assertNull(vm.state.value.photoSlots[PhotoKind.FRONT])
        assertEquals(listOf("/prev.jpg"), processor.deleted)
    }

    @Test fun `optional profile photos do not unlock step 4 by themselves`() {
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.PROFILE_LEFT, "content://l")
        vm.onPhotoSelected(PhotoKind.PROFILE_RIGHT, "content://r")
        assertFalse(vm.state.value.canProceed(4))
    }

    @Test fun `restoring a draft keeps only photos that still exist`() {
        processor.existing += "/kept.jpg"
        val saved = AvatarDraft(
            gender = Gender.MALE, age = 30, currentStep = 4,
            photoPaths = mapOf(PhotoKind.FRONT to "/kept.jpg", PhotoKind.PROFILE_LEFT to "/gone.jpg"),
        )
        draftRepo.restorable = RestorableDraft(saved, DraftSource.LOCAL)
        val vm = vm()
        vm.onRestoreAccept()
        val s = vm.state.value
        assertEquals(mapOf(PhotoKind.FRONT to "/kept.jpg"), s.draft.photoPaths)
        assertEquals(mapOf<PhotoKind, PhotoSlot>(PhotoKind.FRONT to PhotoSlot.Accepted("/kept.jpg")), s.photoSlots)
        assertTrue(s.canProceed(4))
    }

    @Test fun `photo paths are saved with the draft on the device`() = runTest {
        val vm = vm()
        vm.onPhotoSelected(PhotoKind.FRONT, "content://front")
        pass(1_000)
        assertEquals("/photos/front.jpg", draftRepo.savedLocal.last().photoPaths[PhotoKind.FRONT])
    }
}

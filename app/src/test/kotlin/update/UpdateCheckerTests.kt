package org.jellyfin.androidtv.update

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class UpdateCheckerTests : FunSpec({
	test("A higher release is newer") {
		UpdateChecker.isNewer("1.0.2", "1.0.1") shouldBe true
		UpdateChecker.isNewer("1.1.0", "1.0.9") shouldBe true
		UpdateChecker.isNewer("1.0.10", "1.0.9") shouldBe true
	}

	test("The same or an older release is not") {
		UpdateChecker.isNewer("1.0.1", "1.0.1") shouldBe false
		UpdateChecker.isNewer("1.0.0", "1.0.1") shouldBe false
	}

	test("Development builds see any release as newer") {
		UpdateChecker.isNewer("1.0.1", "0.0.0-dev.1") shouldBe true
	}
})

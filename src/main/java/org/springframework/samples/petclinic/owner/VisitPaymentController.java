/*
 * Copyright 2012-2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.springframework.samples.petclinic.owner;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Marks a visit as paid from the owner details page.
 * <p>
 * Kept apart from {@link VisitController}, whose model attribute adds an empty
 * {@link Visit} to the pet before every handler: saving the owner there would persist
 * that empty visit.
 */
@Controller
class VisitPaymentController {

	private final OwnerRepository owners;

	public VisitPaymentController(OwnerRepository owners) {
		this.owners = owners;
	}

	@PostMapping("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay")
	public String markVisitPaid(@PathVariable int ownerId, @PathVariable int petId, @PathVariable int visitId,
			RedirectAttributes redirectAttributes) {
		Owner owner = this.owners.findById(ownerId)
			.orElseThrow(() -> new IllegalArgumentException(
					"Owner not found with id: " + ownerId + ". Please ensure the ID is correct "));
		Visit visit = owner.getVisit(petId, visitId);
		if (visit == null) {
			throw new IllegalArgumentException(
					"Visit with id " + visitId + " not found for pet " + petId + " of owner " + ownerId + ".");
		}

		if (!visit.isPaid()) {
			visit.setPaid(true);
			this.owners.save(owner);
		}
		redirectAttributes.addFlashAttribute("message", "Visit marked as paid");
		return "redirect:/owners/{ownerId}";
	}

}

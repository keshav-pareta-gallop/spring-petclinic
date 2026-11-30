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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledInNativeImage;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Test class for {@link VisitPaymentController}
 */
@WebMvcTest(VisitPaymentController.class)
@DisabledInNativeImage
@DisabledInAotMode
class VisitPaymentControllerTests {

	private static final int TEST_OWNER_ID = 6;

	private static final int OTHER_OWNER_ID = 1;

	private static final int TEST_PET_ID = 8;

	private static final int OTHER_PET_ID = 1;

	private static final int UNPAID_VISIT_ID = 2;

	private static final int PAID_VISIT_ID = 4;

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private OwnerRepository owners;

	private Visit unpaid;

	private Visit paid;

	@BeforeEach
	void setup() {
		Owner owner = new Owner();
		owner.setId(TEST_OWNER_ID);
		Pet pet = new Pet();
		pet.setId(TEST_PET_ID);
		pet.setName("Samantha");
		owner.addPet(pet);
		this.unpaid = visit(UNPAID_VISIT_ID, "45.00", false);
		this.paid = visit(PAID_VISIT_ID, "300.00", true);
		pet.addVisit(this.unpaid);
		pet.addVisit(this.paid);
		given(this.owners.findById(TEST_OWNER_ID)).willReturn(Optional.of(owner));

		Owner other = new Owner();
		other.setId(OTHER_OWNER_ID);
		Pet otherPet = new Pet();
		otherPet.setId(OTHER_PET_ID);
		otherPet.setName("Leo");
		other.addPet(otherPet);
		given(this.owners.findById(OTHER_OWNER_ID)).willReturn(Optional.of(other));
	}

	private static Visit visit(int id, String fee, boolean paid) {
		Visit visit = new Visit();
		visit.setId(id);
		visit.setDate(LocalDate.of(2011, 3, 4));
		visit.setDescription("visit " + id);
		visit.setFee(new BigDecimal(fee));
		visit.setPaid(paid);
		return visit;
	}

	@Test
	void markUnpaidVisitPaidRedirectsWithMessage() throws Exception {
		ArgumentCaptor<Owner> saved = ArgumentCaptor.forClass(Owner.class);

		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay", TEST_OWNER_ID, TEST_PET_ID,
					UNPAID_VISIT_ID))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/owners/" + TEST_OWNER_ID))
			.andExpect(flash().attribute("message", "Visit marked as paid"));

		verify(this.owners).save(saved.capture());
		assertThat(saved.getValue().getVisit(TEST_PET_ID, UNPAID_VISIT_ID).isPaid()).isTrue();
		assertThat(saved.getValue().getBalanceDue()).isEqualByComparingTo("0.00");
	}

	@Test
	void markAlreadyPaidVisitPaidIsNoOpAndRedirects() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay", TEST_OWNER_ID, TEST_PET_ID,
					PAID_VISIT_ID))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/owners/" + TEST_OWNER_ID))
			.andExpect(flash().attribute("message", "Visit marked as paid"));

		assertThat(this.paid.isPaid()).isTrue();
		assertThat(this.unpaid.isPaid()).isFalse();
		verify(this.owners, never()).save(any(Owner.class));
	}

	@Test
	void markUnknownVisitPaidIsRejected() {
		assertThatThrownBy(() -> mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay", TEST_OWNER_ID, TEST_PET_ID, 99)))
			.hasRootCauseInstanceOf(IllegalArgumentException.class);

		verify(this.owners, never()).save(any(Owner.class));
	}

	@Test
	void markVisitOfPetNotOwnedByOwnerIsRejected() {
		assertThatThrownBy(() -> mockMvc.perform(post("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay",
				OTHER_OWNER_ID, TEST_PET_ID, UNPAID_VISIT_ID)))
			.hasRootCauseInstanceOf(IllegalArgumentException.class);

		assertThat(this.unpaid.isPaid()).isFalse();
		verify(this.owners, never()).save(any(Owner.class));
	}

	@Test
	void markVisitPaidForUnknownOwnerIsRejected() {
		assertThatThrownBy(() -> mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/{visitId}/pay", 42, TEST_PET_ID, UNPAID_VISIT_ID)))
			.hasRootCauseInstanceOf(IllegalArgumentException.class);

		verify(this.owners, never()).save(any(Owner.class));
	}

}

/*
 * Copyright 2012-2025 the original author or authors.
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
import static org.hamcrest.Matchers.containsString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledInNativeImage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Test class for {@link VisitController}
 *
 * @author Colin But
 * @author Wick Dynex
 */
@WebMvcTest(VisitController.class)
@DisabledInNativeImage
@DisabledInAotMode
class VisitControllerTests {

	private static final int TEST_OWNER_ID = 1;

	private static final int TEST_PET_ID = 1;

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private OwnerRepository owners;

	private Pet pet;

	@BeforeEach
	void init() {
		Owner owner = new Owner();
		Pet pet = new Pet();
		owner.addPet(pet);
		pet.setId(TEST_PET_ID);
		Visit previous = new Visit();
		previous.setId(1);
		previous.setDate(LocalDate.of(2010, 3, 4));
		previous.setDescription("rabies shot");
		previous.setFee(new BigDecimal("45.00"));
		previous.setPaid(true);
		pet.addVisit(previous);
		this.pet = pet;
		given(this.owners.findById(TEST_OWNER_ID)).willReturn(Optional.of(owner));
	}

	@Test
	void initNewVisitForm() throws Exception {
		mockMvc.perform(get("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
	}

	@Test
	void processNewVisitFormSuccess() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("name", "George")
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Visit Description"))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/{ownerId}"));
	}

	@Test
	void processNewVisitFormHasErrors() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID).param("name",
					"George"))
			.andExpect(model().attributeHasErrors("visit"))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
	}

	@Test
	void processNewVisitFormHasErrorsWhenVisitDateIsNotInFuture() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("name", "George")
				.param("date", LocalDate.now().toString())
				.param("description", "Visit Description"))
			.andExpect(model().attributeHasFieldErrors("visit", "date"))
			.andExpect(model().attributeHasFieldErrorCode("visit", "date", "typeMismatch.visitDate"))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
	}

	@Test
	void processNewVisitFormHasErrorsWhenDescriptionIsTooLong() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("name", "George")
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "a".repeat(256)))
			.andExpect(model().attributeHasFieldErrors("visit", "description"))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
	}

	@Test
	void initNewVisitFormRendersFeeAndPaidInputs() throws Exception {
		mockMvc.perform(get("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("type=\"number\" min=\"0\" step=\"0.01\"")))
			.andExpect(content().string(containsString("name=\"fee\" value=\"0.00\"")))
			.andExpect(content().string(containsString("type=\"checkbox\"")))
			.andExpect(content().string(containsString("name=\"paid\"")))
			.andExpect(content().string(containsString("name=\"_paid\"")))
			// previous visits table shows the fee with 2 decimals and the paid state
			.andExpect(content().string(containsString("45.00")))
			.andExpect(content().string(containsString("rabies shot")));
	}

	@Test
	void processNewVisitFormWithFeeAndPaidSuccess() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Dental cleaning")
				.param("fee", "12.50")
				.param("paid", "true")
				.param("_paid", "on"))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/{ownerId}"));

		verify(this.owners).save(any(Owner.class));
		Visit saved = savedVisit("Dental cleaning");
		assertThat(saved.getFee()).isEqualByComparingTo("12.50");
		assertThat(saved.isPaid()).isTrue();
	}

	@Test
	void processNewVisitFormWithDefaultFeeAndPaidOmittedSuccess() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Checkup")
				.param("fee", "0.00")
				.param("_paid", "on"))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/{ownerId}"));

		Visit saved = savedVisit("Checkup");
		assertThat(saved.getFee()).isEqualByComparingTo("0.00");
		assertThat(saved.isPaid()).isFalse();
	}

	@Test
	void processNewVisitFormWithoutFeeParamKeepsDefaultFee() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Checkup"))
			.andExpect(status().is3xxRedirection());

		Visit saved = savedVisit("Checkup");
		assertThat(saved.getFee()).isEqualByComparingTo("0.00");
		assertThat(saved.isPaid()).isFalse();
	}

	@Test
	void processNewVisitFormHasErrorsWhenFeeNegative() throws Exception {
		assertFeeRejected("-1");
	}

	@Test
	void processNewVisitFormHasErrorsWhenFeeNotNumeric() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Checkup")
				.param("fee", "abc"))
			.andExpect(model().attributeHasFieldErrorCode("visit", "fee", "typeMismatch"))
			.andExpect(content().string(containsString("must be a valid amount")))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
		verify(this.owners, never()).save(any(Owner.class));
	}

	@Test
	void processNewVisitFormHasErrorsWhenFeeHasThreeDecimals() throws Exception {
		assertFeeRejected("12.345");
	}

	@Test
	void processNewVisitFormHasErrorsWhenFeeEmpty() throws Exception {
		assertFeeRejected("");
	}

	private void assertFeeRejected(String fee) throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/pets/{petId}/visits/new", TEST_OWNER_ID, TEST_PET_ID)
				.param("date", LocalDate.now().plusDays(1).toString())
				.param("description", "Checkup")
				.param("fee", fee))
			.andExpect(model().attributeHasFieldErrors("visit", "fee"))
			.andExpect(content().string(containsString("has-error")))
			.andExpect(status().isOk())
			.andExpect(view().name("pets/createOrUpdateVisitForm"));
		verify(this.owners, never()).save(any(Owner.class));
	}

	private Visit savedVisit(String description) {
		return this.pet.getVisits()
			.stream()
			.filter(v -> description.equals(v.getDescription()))
			.findFirst()
			.orElseThrow();
	}

}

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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledInNativeImage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.aot.DisabledInAotMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Test class for {@link OwnerController}
 *
 * @author Colin But
 * @author Wick Dynex
 */
@WebMvcTest(OwnerController.class)
@DisabledInNativeImage
@DisabledInAotMode
class OwnerControllerTests {

	private static final int TEST_OWNER_ID = 1;

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private OwnerRepository owners;

	private Owner george() {
		Owner george = new Owner();
		george.setId(TEST_OWNER_ID);
		george.setFirstName("George");
		george.setLastName("Franklin");
		george.setAddress("110 W. Liberty St.");
		george.setCity("Madison");
		george.setTelephone("6085551023");
		Pet max = new Pet();
		PetType dog = new PetType();
		dog.setName("dog");
		max.setType(dog);
		max.setName("Max");
		max.setBirthDate(LocalDate.now());
		george.addPet(max);
		max.setId(1);
		return george;
	}

	@BeforeEach
	void setup() {

		Owner george = george();
		given(this.owners.findByLastNameStartingWith(eq("Franklin"), any(Pageable.class)))
			.willReturn(new PageImpl<>(List.of(george)));

		given(this.owners.findById(TEST_OWNER_ID)).willReturn(Optional.of(george));
		Visit visit = new Visit();
		visit.setDate(LocalDate.now());
		george.getPet("Max").getVisits().add(visit);

	}

	@Test
	void initCreationForm() throws Exception {
		mockMvc.perform(get("/owners/new"))
			.andExpect(status().isOk())
			.andExpect(model().attributeExists("owner"))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void processCreationFormSuccess() throws Exception {
		mockMvc
			.perform(post("/owners/new").param("firstName", "Joe")
				.param("lastName", "Bloggs")
				.param("address", "123 Caramel Street")
				.param("city", "London")
				.param("telephone", "1316761638"))
			.andExpect(status().is3xxRedirection());
	}

	@Test
	void processCreationFormHasErrors() throws Exception {
		mockMvc
			.perform(post("/owners/new").param("firstName", "Joe").param("lastName", "Bloggs").param("city", "London"))
			.andExpect(status().isOk())
			.andExpect(model().attributeHasErrors("owner"))
			.andExpect(model().attributeHasFieldErrors("owner", "address"))
			.andExpect(model().attributeHasFieldErrors("owner", "telephone"))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void processCreationFormRejectsCityLongerThanColumn() throws Exception {
		mockMvc
			.perform(post("/owners/new").param("firstName", "Joe")
				.param("lastName", "Bloggs")
				.param("address", "123 Caramel Street")
				.param("city", "C".repeat(81))
				.param("telephone", "1316761638"))
			.andExpect(status().isOk())
			.andExpect(model().attributeHasErrors("owner"))
			.andExpect(model().attributeHasFieldErrors("owner", "city"))
			.andExpect(model().attributeHasFieldErrorCode("owner", "city", "Size"))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void processCreationFormRejectsAddressLongerThanColumn() throws Exception {
		mockMvc
			.perform(post("/owners/new").param("firstName", "Joe")
				.param("lastName", "Bloggs")
				.param("address", "A".repeat(256))
				.param("city", "London")
				.param("telephone", "1316761638"))
			.andExpect(status().isOk())
			.andExpect(model().attributeHasErrors("owner"))
			.andExpect(model().attributeHasFieldErrors("owner", "address"))
			.andExpect(model().attributeHasFieldErrorCode("owner", "address", "Size"))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void initFindForm() throws Exception {
		mockMvc.perform(get("/owners/find"))
			.andExpect(status().isOk())
			.andExpect(model().attributeExists("owner"))
			.andExpect(view().name("owners/findOwners"));
	}

	@Test
	void processFindFormSuccess() throws Exception {
		Page<Owner> tasks = new PageImpl<>(List.of(george(), new Owner()));
		when(this.owners.findByLastNameStartingWith(anyString(), any(Pageable.class))).thenReturn(tasks);
		mockMvc.perform(get("/owners?page=1")).andExpect(status().isOk()).andExpect(view().name("owners/ownersList"));
	}

	@Test
	void processFindFormRedirectsOutOfBoundsPageToFirstPage() throws Exception {
		for (int page : List.of(0, 2)) {
			mockMvc.perform(get("/owners").param("page", Integer.toString(page)).param("lastName", "Franklin"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/owners?page=1&lastName=Franklin"));
		}
	}

	@Test
	void processFindFormByLastName() throws Exception {
		Page<Owner> tasks = new PageImpl<>(List.of(george()));
		when(this.owners.findByLastNameStartingWith(eq("Franklin"), any(Pageable.class))).thenReturn(tasks);
		mockMvc.perform(get("/owners?page=1").param("lastName", "Franklin"))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/" + TEST_OWNER_ID));
	}

	@Test
	void processFindFormIgnoresSurroundingWhitespace() throws Exception {
		Page<Owner> tasks = new PageImpl<>(List.of(george()));
		when(this.owners.findByLastNameStartingWith(eq("Franklin"), any(Pageable.class))).thenReturn(tasks);

		for (String lastName : List.of(" Franklin", "Franklin ", " Franklin ")) {
			mockMvc.perform(get("/owners?page=1").param("lastName", lastName))
				.andExpect(status().is3xxRedirection())
				.andExpect(view().name("redirect:/owners/" + TEST_OWNER_ID));
		}

		verify(this.owners, times(3)).findByLastNameStartingWith(eq("Franklin"), any(Pageable.class));
	}

	@Test
	void processFindFormWithWhitespaceOnlyLastNameReturnsAllOwners() throws Exception {
		Page<Owner> tasks = new PageImpl<>(List.of(george(), new Owner()));
		when(this.owners.findByLastNameStartingWith(eq(""), any(Pageable.class))).thenReturn(tasks);

		mockMvc.perform(get("/owners?page=1").param("lastName", "   "))
			.andExpect(status().isOk())
			.andExpect(view().name("owners/ownersList"));

		verify(this.owners).findByLastNameStartingWith(eq(""), any(Pageable.class));
	}

	@Test
	void processFindFormNoOwnersFound() throws Exception {
		Page<Owner> tasks = new PageImpl<>(List.of());
		when(this.owners.findByLastNameStartingWith(eq("Unknown Surname"), any(Pageable.class))).thenReturn(tasks);
		mockMvc.perform(get("/owners?page=1").param("lastName", "Unknown Surname"))
			.andExpect(status().isOk())
			.andExpect(model().attributeHasFieldErrors("owner", "lastName"))
			.andExpect(model().attributeHasFieldErrorCode("owner", "lastName", "notFound"))
			.andExpect(view().name("owners/findOwners"));

	}

	@Test
	void initUpdateOwnerForm() throws Exception {
		mockMvc.perform(get("/owners/{ownerId}/edit", TEST_OWNER_ID))
			.andExpect(status().isOk())
			.andExpect(model().attributeExists("owner"))
			.andExpect(model().attribute("owner", hasProperty("lastName", is("Franklin"))))
			.andExpect(model().attribute("owner", hasProperty("firstName", is("George"))))
			.andExpect(model().attribute("owner", hasProperty("address", is("110 W. Liberty St."))))
			.andExpect(model().attribute("owner", hasProperty("city", is("Madison"))))
			.andExpect(model().attribute("owner", hasProperty("telephone", is("6085551023"))))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void processUpdateOwnerFormSuccess() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/edit", TEST_OWNER_ID).param("firstName", "Joe")
				.param("lastName", "Bloggs")
				.param("address", "123 Caramel Street")
				.param("city", "London")
				.param("telephone", "1616291589"))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/{ownerId}"));
	}

	@Test
	void processUpdateOwnerFormUnchangedSuccess() throws Exception {
		mockMvc.perform(post("/owners/{ownerId}/edit", TEST_OWNER_ID))
			.andExpect(status().is3xxRedirection())
			.andExpect(view().name("redirect:/owners/{ownerId}"));
	}

	@Test
	void processUpdateOwnerFormHasErrors() throws Exception {
		mockMvc
			.perform(post("/owners/{ownerId}/edit", TEST_OWNER_ID).param("firstName", "Joe")
				.param("lastName", "Bloggs")
				.param("address", "")
				.param("telephone", ""))
			.andExpect(status().isOk())
			.andExpect(model().attributeHasErrors("owner"))
			.andExpect(model().attributeHasFieldErrors("owner", "address"))
			.andExpect(model().attributeHasFieldErrors("owner", "telephone"))
			.andExpect(view().name("owners/createOrUpdateOwnerForm"));
	}

	@Test
	void showOwner() throws Exception {
		mockMvc.perform(get("/owners/{ownerId}", TEST_OWNER_ID))
			.andExpect(status().isOk())
			.andExpect(model().attribute("owner", hasProperty("lastName", is("Franklin"))))
			.andExpect(model().attribute("owner", hasProperty("firstName", is("George"))))
			.andExpect(model().attribute("owner", hasProperty("address", is("110 W. Liberty St."))))
			.andExpect(model().attribute("owner", hasProperty("city", is("Madison"))))
			.andExpect(model().attribute("owner", hasProperty("telephone", is("6085551023"))))
			.andExpect(model().attribute("owner", hasProperty("pets", not(empty()))))
			.andExpect(model().attribute("owner",
					hasProperty("pets", hasItem(hasProperty("visits", hasSize(greaterThan(0)))))))
			.andExpect(view().name("owners/ownerDetails"));
	}

	@Test
	void processUpdateOwnerFormWithIdMismatch() throws Exception {
		int pathOwnerId = 1;

		Owner owner = new Owner();
		owner.setId(2);
		owner.setFirstName("John");
		owner.setLastName("Doe");
		owner.setAddress("Center Street");
		owner.setCity("New York");
		owner.setTelephone("0123456789");

		when(owners.findById(pathOwnerId)).thenReturn(Optional.of(owner));

		mockMvc.perform(MockMvcRequestBuilders.post("/owners/{ownerId}/edit", pathOwnerId).flashAttr("owner", owner))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/owners/" + pathOwnerId + "/edit"))
			.andExpect(flash().attributeExists("error"));
	}

	private static final int BILLED_OWNER_ID = 6;

	private static final int PAID_VISIT_ID = 1;

	private static final int UNPAID_VISIT_ID = 2;

	private Owner billedOwner() {
		Owner jean = new Owner();
		jean.setId(BILLED_OWNER_ID);
		jean.setFirstName("Jean");
		jean.setLastName("Coleman");
		jean.setAddress("105 N. Lake St.");
		jean.setCity("Monona");
		jean.setTelephone("6085552654");
		Pet max = new Pet();
		PetType cat = new PetType();
		cat.setName("cat");
		max.setType(cat);
		max.setName("Max");
		max.setBirthDate(LocalDate.now().minusYears(2));
		jean.addPet(max);
		max.setId(8);
		Visit paid = new Visit();
		paid.setId(PAID_VISIT_ID);
		paid.setDate(LocalDate.now().minusDays(10));
		paid.setDescription("rabies shot");
		paid.setFee(new BigDecimal("45.00"));
		paid.setPaid(true);
		Visit unpaid = new Visit();
		unpaid.setId(UNPAID_VISIT_ID);
		unpaid.setDate(LocalDate.now().minusDays(5));
		unpaid.setDescription("neutered");
		unpaid.setFee(new BigDecimal("1180.00"));
		unpaid.setPaid(false);
		max.addVisit(paid);
		max.addVisit(unpaid);
		return jean;
	}

	@Test
	void showOwnerDisplaysFeesStatusAndBalanceDue() throws Exception {
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(billedOwner()));

		mockMvc.perform(get("/owners/{ownerId}", BILLED_OWNER_ID))
			.andExpect(status().isOk())
			.andExpect(view().name("owners/ownerDetails"))
			.andExpect(
					model().attribute("owner", hasProperty("balanceDue", comparesEqualTo(new BigDecimal("1180.00")))))
			.andExpect(content().string(containsString("id=\"balance-due\"")))
			.andExpect(content().string(containsString("1,180.00")))
			.andExpect(content().string(containsString("45.00")))
			.andExpect(content().string(containsString("badge-paid")))
			.andExpect(content().string(containsString("badge-unpaid")))
			.andExpect(content().string(containsString("action=\"/owners/6/visits/2/paid\"")))
			.andExpect(content().string(not(containsString("action=\"/owners/6/visits/1/paid\""))));
	}

	@Test
	void showOwnerDisplaysZeroBalanceWhenNothingIsDue() throws Exception {
		Owner owner = billedOwner();
		owner.getVisit(UNPAID_VISIT_ID).markPaid();
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(owner));

		mockMvc.perform(get("/owners/{ownerId}", BILLED_OWNER_ID))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("balance-zero")))
			.andExpect(content().string(containsString("0.00")))
			.andExpect(content().string(not(containsString("/visits/2/paid"))));
	}

	@Test
	void processMarkVisitPaidMarksVisitSavesAndRedirects() throws Exception {
		Owner owner = billedOwner();
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(owner));

		mockMvc.perform(post("/owners/{ownerId}/visits/{visitId}/paid", BILLED_OWNER_ID, UNPAID_VISIT_ID))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/owners/" + BILLED_OWNER_ID))
			.andExpect(flash().attribute("message", "Visit marked as paid"));

		assertThat(owner.getVisit(UNPAID_VISIT_ID).isPaid()).isTrue();
		assertThat(owner.getBalanceDue()).isEqualByComparingTo("0.00");
		verify(this.owners).save(owner);
	}

	@Test
	void processMarkVisitPaidIsIdempotentForAlreadyPaidVisit() throws Exception {
		Owner owner = billedOwner();
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(owner));

		mockMvc.perform(post("/owners/{ownerId}/visits/{visitId}/paid", BILLED_OWNER_ID, PAID_VISIT_ID))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/owners/" + BILLED_OWNER_ID))
			.andExpect(flash().attributeExists("message"));

		assertThat(owner.getVisit(PAID_VISIT_ID).isPaid()).isTrue();
		assertThat(owner.getBalanceDue()).isEqualByComparingTo("1180.00");
	}

	@Test
	void processMarkVisitPaidRejectsUnknownVisit() {
		Owner owner = billedOwner();
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(owner));

		assertThatThrownBy(() -> mockMvc.perform(post("/owners/{ownerId}/visits/{visitId}/paid", BILLED_OWNER_ID, 999)))
			.hasRootCauseInstanceOf(IllegalArgumentException.class)
			.hasRootCauseMessage("Visit not found with id: 999 for owner with id: 6.");

		assertThat(owner.getBalanceDue()).isEqualByComparingTo("1180.00");
		verify(this.owners, never()).save(any(Owner.class));
	}

	@Test
	void processMarkVisitPaidRejectsVisitOfAnotherOwner() {
		Owner other = billedOwner();
		given(this.owners.findById(BILLED_OWNER_ID)).willReturn(Optional.of(other));

		// George (TEST_OWNER_ID) has no visit with id UNPAID_VISIT_ID; it belongs to
		// owner 6
		assertThatThrownBy(
				() -> mockMvc.perform(post("/owners/{ownerId}/visits/{visitId}/paid", TEST_OWNER_ID, UNPAID_VISIT_ID)))
			.hasRootCauseInstanceOf(IllegalArgumentException.class);

		assertThat(other.getVisit(UNPAID_VISIT_ID).isPaid()).isFalse();
		verify(this.owners, never()).save(any(Owner.class));
	}

}

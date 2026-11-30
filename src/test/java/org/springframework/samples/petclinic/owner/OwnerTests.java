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

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OwnerTests {

	@Test
	void addPetAddsPersistedPet() {
		Owner owner = new Owner();
		Pet pet = new Pet();
		pet.setId(5);
		pet.setName("Buddy");

		owner.addPet(pet);

		assertTrue(owner.getPets().contains(pet));
		assertEquals(1, owner.getPets().size());
	}

	@Test
	void addPetDoesNotAddDuplicatePet() {
		Owner owner = new Owner();
		Pet pet = new Pet();
		pet.setId(5);
		pet.setName("Buddy");

		owner.addPet(pet);
		owner.addPet(pet);

		assertEquals(1, owner.getPets().size());
	}

	private static Pet pet(int id, String name) {
		Pet pet = new Pet();
		pet.setId(id);
		pet.setName(name);
		return pet;
	}

	private static Visit visit(int id, String fee, boolean paid) {
		Visit visit = new Visit();
		visit.setId(id);
		visit.setDescription("visit " + id);
		visit.setFee(new BigDecimal(fee));
		visit.setPaid(paid);
		return visit;
	}

	@Test
	void balanceDueIsZeroWhenOwnerHasNoPetsOrVisits() {
		Owner owner = new Owner();
		assertThat(owner.getBalanceDue()).isNotNull().isEqualByComparingTo("0.00");
		assertThat(owner.getBalanceDue().scale()).isEqualTo(2);

		owner.addPet(pet(1, "Leo"));
		assertThat(owner.getBalanceDue()).isNotNull().isEqualByComparingTo("0.00");
		assertThat(owner.getBalanceDue()).hasToString("0.00");
	}

	@Test
	void balanceDueIsZeroWhenAllVisitsArePaid() {
		Owner owner = new Owner();
		Pet leo = pet(1, "Leo");
		owner.addPet(leo);
		leo.addVisit(visit(1, "45.00", true));
		leo.addVisit(visit(2, "200.00", true));

		assertThat(owner.getBalanceDue()).hasToString("0.00");
	}

	@Test
	void balanceDueSumsOnlyUnpaidVisits() {
		Owner owner = new Owner();
		Pet leo = pet(1, "Leo");
		owner.addPet(leo);
		leo.addVisit(visit(1, "45.00", true));
		leo.addVisit(visit(2, "45.00", false));
		leo.addVisit(visit(3, "180.00", false));

		assertThat(owner.getBalanceDue()).isEqualByComparingTo("225.00");
	}

	@Test
	void balanceDueSumsUnpaidVisitsAcrossMultiplePets() {
		Owner owner = new Owner();
		Pet samantha = pet(7, "Samantha");
		Pet max = pet(8, "Max");
		owner.addPet(samantha);
		owner.addPet(max);
		samantha.addVisit(visit(1, "45.00", true));
		max.addVisit(visit(2, "45.00", false));
		max.addVisit(visit(3, "180.00", false));
		samantha.addVisit(visit(4, "200.00", true));
		samantha.addVisit(visit(5, "12.50", false));

		assertThat(owner.getBalanceDue()).hasToString("237.50");
	}

	@Test
	void balanceDueKeepsDecimalPrecision() {
		Owner owner = new Owner();
		Pet leo = pet(1, "Leo");
		owner.addPet(leo);
		leo.addVisit(visit(1, "0.10", false));
		leo.addVisit(visit(2, "0.20", false));

		assertThat(owner.getBalanceDue()).isEqualByComparingTo("0.30");
		assertThat(owner.getBalanceDue()).hasToString("0.30");
	}

	@Test
	void balanceDueUpdatesWhenVisitIsMarkedPaid() {
		Owner owner = new Owner();
		Pet leo = pet(1, "Leo");
		owner.addPet(leo);
		leo.addVisit(visit(1, "45.00", false));
		leo.addVisit(visit(2, "180.00", false));

		owner.getVisit(1).markPaid();

		assertThat(owner.getBalanceDue()).isEqualByComparingTo("180.00");
	}

	@Test
	void getVisitFindsVisitAcrossPets() {
		Owner owner = new Owner();
		Pet samantha = pet(7, "Samantha");
		Pet max = pet(8, "Max");
		owner.addPet(samantha);
		owner.addPet(max);
		Visit first = visit(1, "45.00", true);
		Visit third = visit(3, "180.00", false);
		samantha.addVisit(first);
		max.addVisit(third);

		assertThat(owner.getVisit(1)).isSameAs(first);
		assertThat(owner.getVisit(3)).isSameAs(third);
	}

	@Test
	void getVisitReturnsNullForUnknownId() {
		Owner owner = new Owner();
		Pet leo = pet(1, "Leo");
		owner.addPet(leo);
		leo.addVisit(visit(1, "45.00", false));

		assertThat(owner.getVisit(99)).isNull();
		assertThat(new Owner().getVisit(1)).isNull();
	}

	@Test
	void markPaidSetsPaidAndIsIdempotent() {
		Visit visit = visit(1, "45.00", false);

		visit.markPaid();
		assertThat(visit.isPaid()).isTrue();

		visit.markPaid();
		assertThat(visit.isPaid()).isTrue();
		assertThat(visit.getFee()).isEqualByComparingTo("45.00");
	}

	@Test
	void newVisitDefaultsToZeroFeeAndUnpaid() {
		Visit visit = new Visit();

		assertThat(visit.getFee()).isNotNull().isEqualByComparingTo("0.00");
		assertThat(visit.isPaid()).isFalse();
	}

}

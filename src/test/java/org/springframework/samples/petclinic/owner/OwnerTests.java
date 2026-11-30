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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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

	@Test
	void balanceDueIsZeroWithNoVisits() {
		Owner owner = new Owner();
		owner.addPet(pet(1, "Buddy"));

		assertEquals(new BigDecimal("0.00"), owner.getBalanceDue());
	}

	@Test
	void balanceDueIsZeroWithNoPets() {
		assertEquals(new BigDecimal("0.00"), new Owner().getBalanceDue());
	}

	@Test
	void balanceDueSumsUnpaidFeesOnly() {
		Owner owner = new Owner();
		Pet buddy = pet(1, "Buddy");
		buddy.addVisit(visit(1, "45.00", false));
		buddy.addVisit(visit(2, "300.00", true));
		buddy.addVisit(visit(3, "12.50", false));
		owner.addPet(buddy);

		assertEquals(new BigDecimal("57.50"), owner.getBalanceDue());
	}

	@Test
	void balanceDueIsZeroWhenEveryVisitIsPaid() {
		Owner owner = new Owner();
		Pet buddy = pet(1, "Buddy");
		buddy.addVisit(visit(1, "45.00", true));
		buddy.addVisit(visit(2, "300.00", true));
		owner.addPet(buddy);

		assertEquals(new BigDecimal("0.00"), owner.getBalanceDue());
	}

	@Test
	void balanceDueSumsUnpaidFeesAcrossPets() {
		Owner owner = new Owner();
		Pet max = pet(7, "Max");
		max.addVisit(visit(1, "45.00", true));
		max.addVisit(visit(4, "300.00", true));
		Pet samantha = pet(8, "Samantha");
		samantha.addVisit(visit(2, "45.00", false));
		samantha.addVisit(visit(3, "250.00", false));
		Pet leo = pet(9, "Leo");
		leo.addVisit(visit(5, "0.00", false));
		owner.addPet(max);
		owner.addPet(samantha);
		owner.addPet(leo);

		assertEquals(new BigDecimal("295.00"), owner.getBalanceDue());
	}

	@Test
	void balanceDueSkipsVisitsWithoutFee() {
		Owner owner = new Owner();
		Pet buddy = pet(1, "Buddy");
		Visit noFee = visit(1, "10.00", false);
		noFee.setFee(null);
		buddy.addVisit(noFee);
		buddy.addVisit(visit(2, "20.00", false));
		owner.addPet(buddy);

		assertEquals(new BigDecimal("20.00"), owner.getBalanceDue());
	}

	@Test
	void getVisitFindsVisitOfOwnPet() {
		Owner owner = new Owner();
		Pet buddy = pet(1, "Buddy");
		Visit visit = visit(3, "12.50", false);
		buddy.addVisit(visit);
		owner.addPet(buddy);

		assertSame(visit, owner.getVisit(1, 3));
	}

	@Test
	void getVisitReturnsNullForUnknownPetOrVisit() {
		Owner owner = new Owner();
		Pet buddy = pet(1, "Buddy");
		buddy.addVisit(visit(3, "12.50", false));
		owner.addPet(buddy);
		Pet other = pet(2, "Other");
		other.addVisit(visit(4, "1.00", false));
		owner.addPet(other);

		assertNull(owner.getVisit(1, 99));
		assertNull(owner.getVisit(99, 3));
		assertNull(owner.getVisit(1, 4));
	}

	@Test
	void newVisitHasZeroFeeAndIsUnpaid() {
		Visit visit = new Visit();

		assertEquals(new BigDecimal("0.00"), visit.getFee());
		assertEquals(false, visit.isPaid());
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

}

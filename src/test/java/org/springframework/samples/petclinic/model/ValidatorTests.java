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

package org.springframework.samples.petclinic.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.samples.petclinic.owner.Visit;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/**
 * @author Michael Isvy Simple test to make sure that Bean Validation is working (useful
 * when upgrading to a new version of Hibernate Validator/ Bean Validation)
 */
class ValidatorTests {

	private Validator createValidator() {
		LocalValidatorFactoryBean localValidatorFactoryBean = new LocalValidatorFactoryBean();
		localValidatorFactoryBean.afterPropertiesSet();
		return localValidatorFactoryBean;
	}

	private <T> ConstraintViolation<T> getOnlyViolation(Set<ConstraintViolation<T>> violations) {
		assertThat(violations).hasSize(1);
		return violations.iterator().next();
	}

	@Test
	void shouldNotValidateWhenFirstNameEmpty() {
		LocaleContextHolder.setLocale(Locale.ENGLISH);

		Person person = new Person();
		person.setFirstName("");
		person.setLastName("smith");

		Validator validator = createValidator();
		Set<ConstraintViolation<Person>> constraintViolations = validator.validate(person);

		ConstraintViolation<Person> violation = getOnlyViolation(constraintViolations);
		assertThat(violation.getPropertyPath()).hasToString("firstName");
		assertThat(violation.getMessage()).isEqualTo("must not be blank");
	}

	@Test
	void shouldNotValidateWhenLastNameEmpty() {
		LocaleContextHolder.setLocale(Locale.ENGLISH);

		Person person = new Person();
		person.setFirstName("George");
		person.setLastName("");

		Validator validator = createValidator();
		Set<ConstraintViolation<Person>> constraintViolations = validator.validate(person);

		ConstraintViolation<Person> violation = getOnlyViolation(constraintViolations);
		assertThat(violation.getPropertyPath()).hasToString("lastName");
		assertThat(violation.getMessage()).isEqualTo("must not be blank");
	}

	private Set<ConstraintViolation<Visit>> validateVisitWithFee(BigDecimal fee) {
		LocaleContextHolder.setLocale(Locale.ENGLISH);
		Visit visit = new Visit();
		visit.setDescription("checkup");
		visit.setFee(fee);
		return createValidator().validate(visit);
	}

	@Test
	void shouldNotValidateWhenFeeNegative() {
		ConstraintViolation<Visit> violation = getOnlyViolation(validateVisitWithFee(new BigDecimal("-1.00")));
		assertThat(violation.getPropertyPath()).hasToString("fee");
		assertThat(violation.getMessage()).isEqualTo("must be greater than or equal to 0.00");
	}

	@Test
	void shouldNotValidateWhenFeeHasThreeDecimals() {
		ConstraintViolation<Visit> violation = getOnlyViolation(validateVisitWithFee(new BigDecimal("12.345")));
		assertThat(violation.getPropertyPath()).hasToString("fee");
		assertThat(violation.getMessage()).startsWith("numeric value out of bounds");
	}

	@Test
	void shouldNotValidateWhenFeeTooLarge() {
		ConstraintViolation<Visit> violation = getOnlyViolation(validateVisitWithFee(new BigDecimal("123456789.00")));
		assertThat(violation.getPropertyPath()).hasToString("fee");
	}

	@Test
	void shouldNotValidateWhenFeeNull() {
		ConstraintViolation<Visit> violation = getOnlyViolation(validateVisitWithFee(null));
		assertThat(violation.getPropertyPath()).hasToString("fee");
		assertThat(violation.getMessage()).isEqualTo("must not be null");
	}

	@Test
	void shouldValidateWhenFeeZero() {
		assertThat(validateVisitWithFee(new BigDecimal("0.00"))).isEmpty();
	}

	@Test
	void shouldValidateWhenFeeHasTwoDecimals() {
		assertThat(validateVisitWithFee(new BigDecimal("12.50"))).isEmpty();
	}

	@Test
	void shouldValidateNewVisitWithDefaultFee() {
		LocaleContextHolder.setLocale(Locale.ENGLISH);
		Visit visit = new Visit();
		visit.setDescription("checkup");

		assertThat(createValidator().validate(visit)).isEmpty();
	}

}

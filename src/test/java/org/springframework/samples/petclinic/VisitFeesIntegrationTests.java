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

package org.springframework.samples.petclinic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * End-to-end check of visit fees against the running app and its sample data: owner 6
 * (Jean Coleman) owes 295.00, and marking visit 2 (45.00) paid lowers it to 250.00.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@DirtiesContext
class VisitFeesIntegrationTests {

	@LocalServerPort
	int port;

	@Test
	void markingVisitPaidLowersBalanceDue() {
		RestClient restClient = RestClient.builder().baseUrl("http://localhost:" + port).build();

		String before = restClient.get().uri("/owners/6").retrieve().body(String.class);
		assertThat(before).contains("Balance due", "id=\"balance-due\" class=\"text-danger\">295.00<", "45.00",
				"250.00", "300.00", "/owners/6/pets/8/visits/2/pay");

		ResponseEntity<Void> paid = restClient.post()
			.uri("/owners/6/pets/8/visits/2/pay")
			.retrieve()
			.toBodilessEntity();
		assertThat(paid.getStatusCode().is2xxSuccessful() || paid.getStatusCode().is3xxRedirection()).isTrue();

		String after = restClient.get().uri("/owners/6").retrieve().body(String.class);
		assertThat(after).contains("id=\"balance-due\" class=\"text-danger\">250.00<")
			.doesNotContain("/owners/6/pets/8/visits/2/pay");

		// a pet that does not belong to the owner is rejected and changes nothing
		assertThatThrownBy(() -> restClient.post().uri("/owners/1/pets/8/visits/3/pay").retrieve().toBodilessEntity())
			.isInstanceOfSatisfying(RestClientResponseException.class,
					e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
		assertThat(restClient.get().uri("/owners/6").retrieve().body(String.class))
			.contains("id=\"balance-due\" class=\"text-danger\">250.00<");
	}

}

package com.basera.hostel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** Needs no database. */
class CityTest {

	@Test
	void choosingACitySearchesAroundIt() throws Exception {
		MockMvc mvc = MockMvcBuilders.standaloneSetup(new StudentController(null, null, null, null)).build();
		mvc.perform(get("/search?city=PATNA")).andExpect(redirectedUrl("/search?lat=25.594&lng=85.138&km=10"));
		mvc.perform(get("/search?city=")).andExpect(redirectedUrl("/"));
		mvc.perform(get("/search?city=nowhere")).andExpect(redirectedUrl("/"));
	}

	@Test
	void everyCityHasPlacesNearby() throws Exception {
		MapPlaces map = new MapPlaces();
		for (City city : City.values()) {
			SearchForm form = new SearchForm(city.latitude, city.longitude, 10, null, null, null, null, null);
			assertThat(map.near(city.latitude, city.longitude, form, List.of())).as(city.getLabel()).hasSizeGreaterThan(5);
		}
	}

}

package com.basera.hostel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

class MapPlacesTest {

	@Test
	void findsTheNearestPlacesOfTheChosenType() throws Exception {
		MapPlaces map = new MapPlaces();
		SearchForm hotels = new SearchForm(28.689, 77.21, 5, null, PlaceType.HOTEL, null, null, null);
		List<MapPlaces.Place> found = map.near(28.689, 77.21, hotels, List.of());
		assertThat(found).hasSize(MapPlaces.LIMIT).allMatch(place -> place.type() == PlaceType.HOTEL && place.distanceMetres() <= 5000);
		assertThat(found).extracting(MapPlaces.Place::distanceMetres).isSorted();

		String first = found.get(0).name();
		HostelSearch.Result listed = new HostelSearch.Result(1L, first.toUpperCase(), "", PlaceType.HOTEL, Gender.COED, 0, 0, 0, 1, null, null);
		assertThat(map.near(28.689, 77.21, hotels, List.of(listed))).extracting(MapPlaces.Place::name).doesNotContain(first);

		// Delhi to Mumbai is about 1,150 km.
		assertThat(MapPlaces.metres(28.6139, 77.2090, 19.0760, 72.8777)).isCloseTo(1_150_000, Offset.offset(10_000.0));
	}

}

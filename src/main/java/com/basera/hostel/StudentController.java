package com.basera.hostel;

import java.security.Principal;
import java.time.Duration;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class StudentController {

	private final HostelSearch search;

	private final MapPlaces mapPlaces;

	private final HostelService hostels;

	private final BookingService bookings;

	StudentController(HostelSearch search, MapPlaces mapPlaces, HostelService hostels, BookingService bookings) {
		this.search = search;
		this.mapPlaces = mapPlaces;
		this.hostels = hostels;
		this.bookings = bookings;
	}

	/** Visitors see the button too. It takes them to the login page first. */
	@ModelAttribute("canBook")
	boolean canBook(HttpServletRequest request) {
		return !request.isUserInRole("OWNER") && !request.isUserInRole("ADMIN");
	}

	@GetMapping("/")
	String home(@RequestHeader(name = "x-vercel-ip-latitude", required = false) Double latitude,
			@RequestHeader(name = "x-vercel-ip-longitude", required = false) Double longitude, Model model) {
		// Vercel's guess from the visitor's internet address, for people whose browser gives no location.
		model.addAttribute("latitude", latitude);
		model.addAttribute("longitude", longitude);
		model.addAttribute("cities", City.values());
		return "index";
	}

	@GetMapping(path = "/search", params = "city")
	String searchCity(@RequestParam String city) {
		return City.named(city)
			.map(c -> "redirect:/search?lat=" + c.latitude + "&lng=" + c.longitude + "&km=10")
			.orElse("redirect:/");
	}

	@GetMapping("/search")
	String search(@Valid @ModelAttribute("form") SearchForm form, BindingResult errors, Model model) {
		if (errors.getTarget() == null) { // a hand-edited link with a value of the wrong type
			return "redirect:/";
		}
		model.addAttribute("types", PlaceType.values());
		model.addAttribute("genders", Gender.values());
		model.addAttribute("results", List.of());
		if (errors.hasErrors()) {
			model.addAttribute("invalid", true);
		}
		else if (form.lat() != null && form.lng() != null) {
			model.addAttribute("latitude", form.lat());
			model.addAttribute("longitude", form.lng());
			var results = search.near(form.lat(), form.lng(), form);
			model.addAttribute("results", results);
			// The map does not know prices, rooms or free beds, so it cannot answer those filters.
			if (form.maxRent() == null && form.gender() == null && form.sharing() == null && form.freeOnly() == null) {
				model.addAttribute("nearby", mapPlaces.near(form.lat(), form.lng(), form, results));
				model.addAttribute("nearbyLimit", MapPlaces.LIMIT);
			}
			model.addAttribute("limit", HostelSearch.LIMIT);
		}
		else {
			return "redirect:/";
		}
		return "search";
	}

	@GetMapping("/hostels/{id}")
	String hostel(@PathVariable Long id, Principal user, HttpServletRequest request, Model model) {
		model.addAttribute("hostel", hostels.publicHostel(id));
		if (request.isUserInRole("STUDENT")) {
			model.addAttribute("saved", hostels.isSaved(Long.valueOf(user.getName()), id));
		}
		return "hostel";
	}

	/** Only students get here, so anyone else logs in first and then lands back on the hostel. */
	@GetMapping("/hostels/{id}/login")
	String logInToSave(@PathVariable Long id) {
		return "redirect:/hostels/" + id;
	}

	@PostMapping("/hostels/{id}/save")
	String save(@PathVariable Long id, @RequestParam boolean saved, Principal user) {
		hostels.setSaved(Long.valueOf(user.getName()), id, saved);
		return "redirect:/hostels/" + id;
	}

	@GetMapping("/saved")
	String saved(Principal user, Model model) {
		model.addAttribute("hostels", hostels.savedBy(Long.valueOf(user.getName())));
		model.addAttribute("bookings", bookings.madeBy(Long.valueOf(user.getName())));
		return "saved";
	}

	@GetMapping("/hostels/{id}/rooms/{roomId}/book")
	String bookForm(@PathVariable Long id, @PathVariable Long roomId, Model model, RedirectAttributes flash) {
		model.addAttribute("form", new BookingForm(null, null));
		return showRoom(id, roomId, model, flash);
	}

	@PostMapping("/hostels/{id}/rooms/{roomId}/book")
	String book(@PathVariable Long id, @PathVariable Long roomId, Principal user,
			@Valid @ModelAttribute("form") BookingForm form, BindingResult errors, Model model, RedirectAttributes flash) {
		String page = showRoom(id, roomId, model, flash);
		if (errors.hasErrors() || !page.equals("book")) {
			return page;
		}
		if (bookings.request(Long.valueOf(user.getName()), roomId, form)) {
			flash.addFlashAttribute("message", "Request sent. The owner's answer will show here.");
		}
		else {
			flash.addFlashAttribute("error", "Request not sent. You can ask once per room and have "
					+ BookingService.MAX_OPEN + " requests waiting at a time.");
		}
		return "redirect:/saved";
	}

	private String showRoom(Long id, Long roomId, Model model, RedirectAttributes flash) {
		HostelView hostel = hostels.publicHostel(id);
		HostelView.Room room = hostel.rooms()
			.stream()
			.filter(r -> r.id().equals(roomId))
			.findFirst()
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		if (room.full()) {
			flash.addFlashAttribute("error", "That room is full now.");
			return "redirect:/hostels/" + id;
		}
		model.addAttribute("hostel", hostel);
		model.addAttribute("room", room);
		return "book";
	}

	@PostMapping("/bookings/{id}/cancel")
	String cancel(@PathVariable Long id, Principal user) {
		bookings.cancel(Long.valueOf(user.getName()), id);
		return "redirect:/saved";
	}

	@GetMapping("/hostels/{id}/beds")
	String beds(@PathVariable Long id, Model model) {
		model.addAttribute("hostel", hostels.publicHostel(id));
		return "hostel :: beds";
	}

	@GetMapping("/photos/{id}")
	ResponseEntity<byte[]> photo(@PathVariable Long id, Principal user, HttpServletRequest request) {
		HostelService.Photo photo = hostels.photo(id, user == null ? null : Long.valueOf(user.getName()),
				request.isUserInRole("ADMIN"));
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(photo.contentType()))
			.cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
			.body(photo.content());
	}

}

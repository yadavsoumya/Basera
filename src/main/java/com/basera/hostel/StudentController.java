package com.basera.hostel;

import java.security.Principal;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class StudentController {

	private final CollegeRepository colleges;

	private final HostelSearch search;

	private final HostelService hostels;

	StudentController(CollegeRepository colleges, HostelSearch search, HostelService hostels) {
		this.colleges = colleges;
		this.search = search;
		this.hostels = hostels;
	}

	@GetMapping("/")
	String home(Model model) {
		model.addAttribute("colleges", colleges.findAllByOrderByCityAscNameAsc());
		return "index";
	}

	@GetMapping("/search")
	String search(@Valid @ModelAttribute("form") SearchForm form, BindingResult errors, Model model) {
		if (errors.getTarget() == null) { // a hand-edited link with a value of the wrong type
			return "redirect:/";
		}
		model.addAttribute("colleges", colleges.findAllByOrderByCityAscNameAsc());
		model.addAttribute("genders", Gender.values());
		model.addAttribute("results", List.of());
		if (errors.hasErrors()) {
			model.addAttribute("invalid", true);
			return "search";
		}
		Optional<College> college = Optional.ofNullable(form.collegeId()).flatMap(colleges::findById);
		if (college.isPresent()) {
			show(model, college.get().getName(), college.get().getLatitude(), college.get().getLongitude(), form);
		}
		else if (form.lat() != null && form.lng() != null) {
			show(model, "your location", form.lat(), form.lng(), form);
		}
		else {
			return "redirect:/";
		}
		return "search";
	}

	private void show(Model model, String place, double latitude, double longitude, SearchForm form) {
		model.addAttribute("place", place);
		model.addAttribute("latitude", latitude);
		model.addAttribute("longitude", longitude);
		model.addAttribute("results", search.near(latitude, longitude, form));
		model.addAttribute("limit", HostelSearch.LIMIT);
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
		return "saved";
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

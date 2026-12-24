package com.basera.hostel;

import java.io.IOException;
import java.security.Principal;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/owner")
class OwnerController {

	private final HostelService hostels;

	private final BookingService bookings;

	OwnerController(HostelService hostels, BookingService bookings) {
		this.hostels = hostels;
		this.bookings = bookings;
	}

	@ModelAttribute("genders")
	Gender[] genders() {
		return Gender.values();
	}

	@ModelAttribute("types")
	PlaceType[] types() {
		return PlaceType.values();
	}

	@GetMapping
	String dashboard(Principal user, Model model) {
		model.addAttribute("hostels", hostels.ownedBy(id(user)));
		model.addAttribute("bookings", bookings.forOwner(id(user)));
		return "owner";
	}

	@PostMapping("/bookings/{bookingId}")
	String decide(Principal user, @PathVariable Long bookingId, @RequestParam boolean accept, RedirectAttributes flash) {
		if (bookings.decide(id(user), bookingId, accept)) {
			flash.addFlashAttribute("message", accept ? "Booking accepted. One bed was taken off the free count."
					: "Booking declined.");
		}
		else {
			flash.addFlashAttribute("error", "Nothing changed. The request is no longer open, or no bed is free.");
		}
		return "redirect:/owner";
	}

	@PostMapping("/rooms/{roomId}/beds")
	String changeBeds(Principal user, @PathVariable Long roomId, @RequestParam int change, RedirectAttributes flash) {
		if (change < -1 || change > 1) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		if (!hostels.changeBeds(id(user), roomId, change)) {
			flash.addFlashAttribute("error", change < 0 ? "There are no free beds left to remove."
					: "Every bed is already free. Edit the place to add more beds.");
		}
		return "redirect:/owner#room-" + roomId;
	}

	@GetMapping("/hostels/new")
	String newHostel(Model model) {
		model.addAttribute("form", new HostelForm(null, null, null, null, null, null, null, null));
		return "hostel-form";
	}

	@PostMapping("/hostels/new")
	String create(Principal user, @Valid @ModelAttribute("form") HostelForm form, BindingResult errors) {
		if (errors.hasErrors()) {
			return "hostel-form";
		}
		return "redirect:/owner/hostels/" + hostels.create(id(user), form);
	}

	@GetMapping("/hostels/{id}")
	String edit(Principal user, @PathVariable Long id, Model model) {
		HostelView h = hostels.owned(id(user), id);
		model.addAttribute("hostel", h);
		model.addAttribute("form", new HostelForm(h.name(), h.address(), h.type(), h.gender(), h.phone(), h.amenities(),
				h.latitude(), h.longitude()));
		return "hostel-form";
	}

	@PostMapping("/hostels/{id}")
	String update(Principal user, @PathVariable Long id, @Valid @ModelAttribute("form") HostelForm form,
			BindingResult errors, Model model, RedirectAttributes flash) {
		if (errors.hasErrors()) {
			model.addAttribute("hostel", hostels.owned(id(user), id));
			return "hostel-form";
		}
		hostels.update(id(user), id, form);
		flash.addFlashAttribute("message", "Details saved.");
		return "redirect:/owner/hostels/" + id;
	}

	@PostMapping("/hostels/{id}/rooms")
	String addRoom(Principal user, @PathVariable Long id, @Valid RoomForm room, BindingResult errors,
			RedirectAttributes flash) {
		if (errors.hasErrors() || room.availableBeds() == null || room.availableBeds() > room.totalBeds()) {
			flash.addFlashAttribute("error", "Room not added. Fill in every box, with free beds no higher than total beds.");
		}
		else {
			hostels.addRoom(id(user), id, room);
			flash.addFlashAttribute("message", "Room type added.");
		}
		return "redirect:/owner/hostels/" + id + "#rooms";
	}

	@PostMapping("/hostels/{id}/rooms/{roomId}")
	String updateRoom(Principal user, @PathVariable Long id, @PathVariable Long roomId, @Valid RoomForm room,
			BindingResult errors, RedirectAttributes flash) {
		if (errors.hasErrors()) {
			flash.addFlashAttribute("error", "Room not saved. Fill in every box with a number above zero.");
		}
		else {
			hostels.updateRoom(id(user), roomId, room);
			flash.addFlashAttribute("message", "Room type saved.");
		}
		return "redirect:/owner/hostels/" + id + "#rooms";
	}

	@PostMapping("/hostels/{id}/rooms/{roomId}/delete")
	String deleteRoom(Principal user, @PathVariable Long id, @PathVariable Long roomId) {
		hostels.deleteRoom(id(user), roomId);
		return "redirect:/owner/hostels/" + id + "#rooms";
	}

	@PostMapping("/hostels/{id}/photos")
	String addPhoto(Principal user, @PathVariable Long id, @RequestParam MultipartFile photo, RedirectAttributes flash)
			throws IOException {
		String error = hostels.addPhoto(id(user), id, photo.getBytes());
		flash.addFlashAttribute(error == null ? "message" : "error", error == null ? "Photo added." : error);
		return "redirect:/owner/hostels/" + id + "#photos";
	}

	@PostMapping("/hostels/{id}/photos/{photoId}/delete")
	String deletePhoto(Principal user, @PathVariable Long id, @PathVariable Long photoId) {
		hostels.deletePhoto(id(user), photoId);
		return "redirect:/owner/hostels/" + id + "#photos";
	}

	private static Long id(Principal user) {
		return Long.valueOf(user.getName());
	}

}

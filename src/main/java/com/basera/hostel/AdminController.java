package com.basera.hostel;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
class AdminController {

	private final HostelService hostels;

	AdminController(HostelService hostels) {
		this.hostels = hostels;
	}

	@GetMapping("/admin")
	String queue(Model model) {
		model.addAttribute("hostels", hostels.pending());
		return "admin";
	}

	@PostMapping("/admin/hostels/{id}")
	String decide(@PathVariable Long id, @RequestParam int version, @RequestParam boolean approve,
			RedirectAttributes flash) {
		if (hostels.decide(id, version, approve)) {
			flash.addFlashAttribute("message", approve ? "Hostel approved. It is now public." : "Hostel rejected.");
		}
		else {
			flash.addFlashAttribute("error", "That hostel changed after you opened this page. Check it again.");
		}
		return "redirect:/admin";
	}

}

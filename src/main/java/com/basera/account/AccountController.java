package com.basera.account;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class AccountController {

	private final AccountService accounts;

	private final AttemptLimiter limiter;

	AccountController(AccountService accounts, AttemptLimiter limiter) {
		this.accounts = accounts;
		this.limiter = limiter;
	}

	@GetMapping("/account")
	String account(HttpServletRequest request) {
		if (request.isUserInRole("ADMIN")) {
			return "redirect:/admin";
		}
		return request.isUserInRole("OWNER") ? "redirect:/owner" : "redirect:/saved";
	}

	@GetMapping("/login")
	String login() {
		return "login";
	}

	@GetMapping("/register")
	String registerForm(@RequestParam(defaultValue = "false") boolean owner, Model model) {
		model.addAttribute("form", new RegisterForm(owner, null, null));
		return "register";
	}

	@PostMapping("/register")
	String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult errors, HttpServletRequest request) {
		if (!errors.hasErrors()) {
			if (!limiter.allow("register:" + request.getRemoteAddr(), 20)) {
				errors.reject("limited", "Too many attempts. Try again in 15 minutes.");
			}
			else if (!accounts.register(form)) {
				errors.rejectValue("email", "taken", "This email already has an account. Log in instead.");
			}
		}
		return errors.hasErrors() ? "register" : "redirect:/login?registered";
	}

	@GetMapping("/forgot-password")
	String forgotForm() {
		return "forgot-password";
	}

	@PostMapping("/forgot-password")
	String forgot(@RequestParam String email, HttpServletRequest request) {
		if (limiter.allow("reset:" + request.getRemoteAddr(), 20)
				&& limiter.allow("reset:" + AccountService.normalize(email), 3)) {
			accounts.sendResetLink(email);
		}
		return "redirect:/forgot-password?sent";
	}

	@GetMapping("/reset-password")
	String resetForm(@RequestParam String token, Model model) {
		model.addAttribute("form", new ResetForm(token, null));
		return "reset-password";
	}

	@PostMapping("/reset-password")
	String reset(@Valid @ModelAttribute("form") ResetForm form, BindingResult errors) {
		if (!errors.hasErrors() && !accounts.resetPassword(form)) {
			errors.reject("expired", "This link has expired or was already used. Ask for a new one.");
		}
		return errors.hasErrors() ? "reset-password" : "redirect:/login?reset";
	}

}

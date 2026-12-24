package com.basera.hostel;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page can use. */
@ControllerAdvice
class PageAttributes {

	@Value("${basera.map.tile-url}")
	private String tileUrl;

	@ModelAttribute("mapTiles")
	String tileUrl() {
		return tileUrl;
	}

	@ModelAttribute("loggedIn")
	boolean loggedIn(Principal user) {
		return user != null;
	}

}

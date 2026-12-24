package com.basera.account;

import java.io.IOException;
import java.time.Duration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.session.jdbc.PostgreSqlJdbcIndexedSessionRepositoryCustomizer;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
class SecurityConfig {

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/** Two requests of one visitor may save the same session at once. */
	@Bean
	PostgreSqlJdbcIndexedSessionRepositoryCustomizer sessionUpserts() {
		return new PostgreSqlJdbcIndexedSessionRepositoryCustomizer();
	}

	@Bean
	SecurityFilterChain security(HttpSecurity http, AttemptLimiter limiter) throws Exception {
		var toAccount = new SavedRequestAwareAuthenticationSuccessHandler();
		toAccount.setDefaultTargetUrl("/account");
		return http
			.authorizeHttpRequests(requests -> requests
				.requestMatchers("/owner/**").hasRole("OWNER")
				.requestMatchers("/admin/**").hasRole("ADMIN")
				.requestMatchers("/saved", "/hostels/*/save", "/hostels/*/login", "/hostels/*/rooms/**", "/bookings/**")
				.hasRole("STUDENT")
				.requestMatchers("/account").authenticated()
				.anyRequest().permitAll())
			.formLogin(form -> form.loginPage("/login").successHandler((request, response, login) -> {
				// Owners stay logged in, so updating beds really is one tap.
				request.getSession().setMaxInactiveInterval((int) Duration.ofDays(30).toSeconds());
				toAccount.onAuthenticationSuccess(request, response, login);
			}))
			.logout(logout -> logout.logoutSuccessUrl("/"))
			.addFilterBefore(new LoginLimitFilter(limiter), UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	private static class LoginLimitFilter extends OncePerRequestFilter {

		private static final RequestMatcher LOGIN = PathPatternRequestMatcher.withDefaults()
			.matcher(HttpMethod.POST, "/login");

		private final AttemptLimiter limiter;

		LoginLimitFilter(AttemptLimiter limiter) {
			this.limiter = limiter;
		}

		@Override
		protected boolean shouldNotFilter(HttpServletRequest request) {
			return !LOGIN.matches(request);
		}

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			String ip = request.getRemoteAddr();
			String email = request.getParameter("username");
			// Keyed by address as well as email, so a stranger cannot lock an owner out.
			if (limiter.allow("login:" + ip, 50)
					&& limiter.allow("login:" + ip + ":" + (email == null ? "" : AccountService.normalize(email)), 10)) {
				chain.doFilter(request, response);
			}
			else {
				response.sendRedirect("/login?limited");
			}
		}

	}

}

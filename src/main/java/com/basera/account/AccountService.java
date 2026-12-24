package com.basera.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountService implements UserDetailsService, ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AccountService.class);

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final JdbcClient jdbc;

	private final JavaMailSender mail;

	@Value("${basera.base-url}")
	private String baseUrl;

	@Value("${basera.mail-from}")
	private String mailFrom;

	@Value("${spring.mail.host}")
	private String mailHost;

	@Value("${basera.admin.email}")
	private String adminEmail;

	@Value("${basera.admin.password}")
	private String adminPassword;

	AccountService(UserRepository users, PasswordEncoder encoder, JdbcClient jdbc, JavaMailSender mail) {
		this.users = users;
		this.encoder = encoder;
		this.jdbc = jdbc;
		this.mail = mail;
	}

	static String normalize(String email) {
		return email.strip().toLowerCase(Locale.ROOT);
	}

	/** The username held in the session is the user's id, so {@code Principal.getName()} gives the id. */
	@Override
	public UserDetails loadUserByUsername(String email) {
		User user = users.findByEmail(normalize(email)).orElseThrow(() -> new UsernameNotFoundException("No such user"));
		return org.springframework.security.core.userdetails.User.withUsername(user.id.toString())
			.password(user.passwordHash)
			.roles(user.role.name())
			.build();
	}

	/** Returns false if the email is already taken. */
	boolean register(RegisterForm form) {
		String email = normalize(form.email());
		if (users.existsByEmail(email)) {
			return false;
		}
		try {
			User.Role role = Boolean.TRUE.equals(form.owner()) ? User.Role.OWNER : User.Role.STUDENT;
			users.save(new User(email, encoder.encode(form.password()), role));
			return true;
		}
		catch (DataIntegrityViolationException e) { // two sign-ups with the same email at once
			return false;
		}
	}

	@Override
	public void run(ApplicationArguments args) {
		if (!adminEmail.isBlank() && !adminPassword.isBlank() && !users.existsByRole(User.Role.ADMIN)) {
			if (users.existsByEmail(normalize(adminEmail))) { // never promoted: anyone could have registered it
				log.error("No admin created: ADMIN_EMAIL already belongs to another account. Use another email.");
				return;
			}
			users.save(new User(normalize(adminEmail), encoder.encode(adminPassword), User.Role.ADMIN));
			log.info("Created the first admin account");
		}
	}

	void sendResetLink(String email) {
		Optional<User> user = users.findByEmail(normalize(email));
		if (user.isEmpty()) {
			return;
		}
		if (mailHost.isBlank()) {
			log.error("Password reset email not sent: MAIL_HOST is not set");
			return;
		}
		byte[] random = new byte[32];
		new SecureRandom().nextBytes(random);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
		jdbc.sql("""
				insert into password_reset_tokens (token_hash, user_id, expires_at)
				values (:hash, :user, now() + interval '30 minutes')
				""").param("hash", hash(token)).param("user", user.get().id).update();
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(mailFrom);
		message.setTo(user.get().email);
		message.setSubject("Reset your Basera password");
		message.setText("""
				Open this link to choose a new password. It works once and expires in 30 minutes.

				%s/reset-password?token=%s

				If you did not ask for this, ignore this email.
				""".formatted(baseUrl, token));
		try {
			mail.send(message);
		}
		catch (MailException e) { // the visitor gets the same reply either way, so an email's existence stays private
			log.error("Password reset email not sent", e);
		}
	}

	/** Returns false if the link is wrong, used or expired. */
	@Transactional
	boolean resetPassword(ResetForm form) {
		Optional<Long> userId = jdbc.sql("""
				update password_reset_tokens set used_at = now()
				where token_hash = :hash and used_at is null and expires_at > now()
				returning user_id
				""").param("hash", hash(form.token())).query(Long.class).optional();
		if (userId.isEmpty()) {
			return false;
		}
		jdbc.sql("update users set password_hash = :hash where id = :id")
			.param("hash", encoder.encode(form.password()))
			.param("id", userId.get())
			.update();
		jdbc.sql("delete from password_reset_tokens where user_id = :id").param("id", userId.get()).update();
		// Log out everywhere, in case someone else knew the old password.
		jdbc.sql("delete from spring_session where principal_name = :id").param("id", userId.get().toString()).update();
		return true;
	}

	private static String hash(String token) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

}

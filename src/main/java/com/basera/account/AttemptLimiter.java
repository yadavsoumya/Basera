package com.basera.account;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Counts attempts in the database, because several copies of the app may run at once. */
@Component
class AttemptLimiter {

	private final JdbcClient jdbc;

	AttemptLimiter(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Records one attempt and says whether it is within {@code max} for the current 15 minutes. */
	boolean allow(String key, int max) {
		jdbc.sql("delete from auth_attempts where window_start < now() - interval '15 minutes'").update();
		return jdbc.sql("""
				insert into auth_attempts as a (key, attempts, window_start) values (:key, 1, now())
				on conflict (key) do update set attempts = a.attempts + 1
				returning attempts
				""").param("key", key.substring(0, Math.min(key.length(), 400))).query(Integer.class).single() <= max;
	}

}

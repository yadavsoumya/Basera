package com.basera;

import javax.sql.DataSource;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
class SampleData implements ApplicationRunner {

	private final JdbcClient jdbc;

	private final DataSource dataSource;

	SampleData(JdbcClient jdbc, DataSource dataSource) {
		this.jdbc = jdbc;
		this.dataSource = dataSource;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (jdbc.sql("select count(*) from colleges").query(Long.class).single() == 0) {
			new ResourceDatabasePopulator(new ClassPathResource("db/sample-data.sql")).execute(dataSource);
		}
	}

}

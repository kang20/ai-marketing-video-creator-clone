package kang20.ytcreator.storage.db.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(before = DataSourceAutoConfiguration.class)
class CoreDataSourceAutoConfiguration {

	@Bean
	@ConfigurationProperties(prefix = "storage.datasource.core")
	HikariConfig coreHikariConfig() {
		return new HikariConfig();
	}

	@Bean
	DataSource coreDataSource(HikariConfig coreHikariConfig) {
		return new HikariDataSource(coreHikariConfig);
	}
}

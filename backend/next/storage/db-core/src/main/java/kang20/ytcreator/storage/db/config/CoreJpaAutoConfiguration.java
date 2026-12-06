package kang20.ytcreator.storage.db.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@AutoConfiguration(
	after = CoreDataSourceAutoConfiguration.class,
	before = {HibernateJpaAutoConfiguration.class, DataJpaRepositoriesAutoConfiguration.class})
@EntityScan(basePackages = "kang20.ytcreator.storage.db")
@EnableJpaRepositories(basePackages = "kang20.ytcreator.storage.db")
class CoreJpaAutoConfiguration {
}

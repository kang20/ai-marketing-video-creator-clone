package kang20.ytcreator.domain;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LayerConventionTest {

	private static final String ROOT = "kang20.ytcreator";

	private static final JavaClasses CLASSES = new ClassFileImporter()
		.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
		.importPackages(ROOT);

	private static final Map<String, Set<String>> ALLOWED = Map.of(
		"auth", Set.of(),
		"payment", Set.of("entitlement"),
		"entitlement", Set.of("job"),
		"credit", Set.of("entitlement"),
		"subscription", Set.of("entitlement"),
		"job", Set.of(),
		"subtitle", Set.of("job"),
		"tts", Set.of("job"),
		"alarm", Set.of("auth", "job"));

	@Test
	@Verification({"credit-022", "credit-025", "entitlement-031", "entitlement-032", "subscription-056"})
	@DisplayName("B1 도메인은 허용 목록에 있는 도메인만 참조한다")
	void 도메인_경계() {
		String layer = ".domain.";

		ALLOWED.forEach((domain, allowed) -> boundaryRule(layer, domain, allowed).check(CLASSES));
	}

	private static ArchRule boundaryRule(String layer, String domain, Set<String> allowed) {
		String[] permitted = Stream.concat(Stream.of(domain), allowed.stream())
			.map(d -> ROOT + ".domain." + d + "..")
			.toArray(String[]::new);

		return noClasses()
			.that().resideInAPackage(ROOT + layer + domain + "..")
			.should().dependOnClassesThat(
				resideInAPackage(ROOT + ".domain..").and(not(resideInAnyPackage(permitted))))
			.allowEmptyShould(true);
	}
}

package kang20.ytcreator;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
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
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;

class LayerConventionTest {

	private static final String ROOT = "kang20.ytcreator";

	private static final JavaClasses CLASSES = new ClassFileImporter()
		.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
		.importPackages(ROOT);

	private static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
		Map.entry("admin", Set.of()),
		Map.entry("auth", Set.of()),
		Map.entry("payment", Set.of("entitlement")),
		Map.entry("entitlement", Set.of("job")),
		Map.entry("credit", Set.of("entitlement")),
		Map.entry("subscription", Set.of("entitlement")),
		Map.entry("job", Set.of()),
		Map.entry("subtitle", Set.of("job")),
		Map.entry("tts", Set.of("job")),
		Map.entry("alarm", Set.of("auth", "subtitle")),
		Map.entry("mypage", Set.of("auth", "job", "entitlement")));

	@Test
	@Verification("credit-022")
	@DisplayName("B1 api 도 자기 도메인과 허용 목록에 있는 도메인만 참조한다")
	void api_도_도메인_경계를_지킨다() {
		String layer = ".api.";

		ALLOWED.forEach((domain, allowed) -> boundaryRule(layer, domain, allowed).check(CLASSES));
	}

	@Test
	@Verification("mypage-009")
	@DisplayName("마이페이지 조회는 auth · job · entitlement 만 참조하고 그 도메인의 내부 부품은 참조하지 않는다")
	void 마이페이지는_세_도메인의_공개_인터페이스만_참조한다() {
		ArchRule rule = noClasses()
			.that().resideInAPackage(ROOT + ".api.mypage..")
			.should().dependOnClassesThat(
				resideInAPackage(ROOT + ".domain..")
					.and(not(resideInAnyPackage(
						ROOT + ".domain.auth.service..", ROOT + ".domain.auth.model..",
						ROOT + ".domain.job.service", ROOT + ".domain.job.model",
						ROOT + ".domain.entitlement.service..", ROOT + ".domain.entitlement.model.."))));

		rule.check(CLASSES);
	}

	@Test
	@Verification("admin-028")
	@DisplayName("domain-admin 밖의 코드는 domain-admin 을 참조하지 않는다 — api 의 운영자 진입점만 예외다")
	void domain_admin_은_아무도_참조하지_않는다() {
		ArchRule rule = noClasses()
			.that().resideOutsideOfPackages(
				ROOT + ".domain.admin..", ROOT + ".api.admin..", ROOT + ".api.support.admin..")
			.should().dependOnClassesThat().resideInAPackage(ROOT + ".domain.admin..");

		rule.check(CLASSES);
	}

	@Test
	@Verification("admin-065")
	@DisplayName("domain-admin 은 domain-core 코드를 참조하지 않는다 — 다른 도메인의 데이터는 db-core 저장소로만 다룬다")
	void domain_admin_은_domain_core_를_참조하지_않는다() {
		ArchRule rule = noClasses()
			.that().resideInAPackage(ROOT + ".domain.admin..")
			.should().dependOnClassesThat(
				resideInAPackage(ROOT + ".domain..")
					.and(not(resideInAnyPackage(ROOT + ".domain.admin..", ROOT + ".domain.auth.."))));

		rule.check(CLASSES);
	}

	@Test
	@DisplayName("B4 support 는 위쪽을 참조하지 않는다 — 공용 부품이 한 도메인에 묶이면 공용이 아니다")
	void support_는_아래에_있다() {
		ArchRule rule = noClasses()
			.that().resideInAPackage(ROOT + ".api.support..")
			.should().dependOnClassesThat(
				resideInAPackage(ROOT + ".api..")
					.and(not(resideInAnyPackage(ROOT + ".api.support..", ROOT + ".api.config.."))))
			.allowEmptyShould(true);

		rule.check(CLASSES);
	}

	@Test
	@DisplayName("B6 HTTP 엔드포인트는 api 아래에만 둔다 — 다른 계층에 생기면 경계 규칙이 그 자리를 안 본다")
	void 컨트롤러는_api_아래에만_있다() {
		ArchRule rule = classes()
			.that().areAnnotatedWith(Controller.class)
			.or().areAnnotatedWith(RestController.class)
			.should().resideInAPackage(ROOT + ".api.*.controller..")
			.allowEmptyShould(true);

		rule.check(CLASSES);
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

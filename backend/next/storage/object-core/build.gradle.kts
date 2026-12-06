val ociSdkVersion: String by project

dependencies {
	implementation(platform("com.oracle.oci.sdk:oci-java-sdk-bom:$ociSdkVersion"))
	implementation("com.oracle.oci.sdk:oci-java-sdk-objectstorage")
	implementation("com.oracle.oci.sdk:oci-java-sdk-common-httpclient-jersey3")
	implementation("org.springframework.boot:spring-boot-starter")

	testImplementation(testFixtures(project(":core-model")))
}

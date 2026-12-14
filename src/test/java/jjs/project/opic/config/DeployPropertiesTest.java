package jjs.project.opic.config;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 배포 설정 확인. 테스트용 application.properties가 main 것을 가리므로 파일을 직접 읽는다.
 * (prod 프로필이 application.properties 위에 덮어쓰는 순서를 그대로 흉내 낸다)
 */
class DeployPropertiesTest {

    private static final String MAIN = "src/main/resources/application.properties";
    private static final String PROD = "src/main/resources/application-prod.properties";


    @Test
    void 로컬_기본값은_지금처럼_동작한다() throws IOException {
        StandardEnvironment env = environment(Map.of());

        assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("update");
        assertThat(env.getProperty("spring.datasource.url")).startsWith("jdbc:mysql://localhost:3306/opic");
        assertThat(env.getProperty("app.frontend-url")).isEqualTo("http://localhost:5173");
        assertThat(env.getProperty("spring.security.oauth2.client.registration.google.redirect-uri"))
                .isEqualTo("{baseUrl}/login/oauth2/code/{registrationId}");
        assertThat(env.getProperty("server.port")).isEqualTo("8080");
    }

    @Test
    void 구글_리디렉션_주소는_환경변수로_바꿀_수_있다() throws IOException {
        StandardEnvironment env = environment(Map.of("GOOGLE_REDIRECT_URI", "https://api.example.com/login/oauth2/code/google"));

        assertThat(env.getProperty("spring.security.oauth2.client.registration.google.redirect-uri"))
                .isEqualTo("https://api.example.com/login/oauth2/code/google");
    }

    @Test
    void prod는_validate이고_환경변수_값을_쓴다() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of(
                "DB_URL", "jdbc:mysql://db:3306/opic",
                "FRONTEND_URL", "https://opic.example.com",
                "STORAGE_PATH", "/var/opic/uploads"));

        assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:mysql://db:3306/opic");
        assertThat(env.getProperty("app.frontend-url")).isEqualTo("https://opic.example.com");
        assertThat(env.getProperty("storage.local.path")).isEqualTo("/var/opic/uploads");
    }

    @Test
    void prod에서_필수_환경변수가_빠지면_로컬_기본값으로_뜨지_않고_실패한다() throws IOException {
        StandardEnvironment env = prodEnvironment(Map.of());

        for (String key : new String[]{"spring.datasource.url", "jwt.secret", "gemini.api-key", "app.frontend-url",
                "app.cors.allowed-origins", "storage.local.path",
                "spring.security.oauth2.client.registration.google.client-id"}) {
            assertThatThrownBy(() -> env.getProperty(key))
                    .as(key)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ========== 유틸성 메소드 ========== //

    private StandardEnvironment environment(Map<String, Object> variables) throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        env.getPropertySources().addFirst(new MapPropertySource("variables", variables));
        env.getPropertySources().addLast(new ResourcePropertySource(new FileSystemResource(MAIN)));
        return env;
    }

    private StandardEnvironment prodEnvironment(Map<String, Object> variables) throws IOException {
        StandardEnvironment env = environment(variables);
        env.getPropertySources().addAfter("variables", new ResourcePropertySource(new FileSystemResource(PROD)));
        return env;
    }
}

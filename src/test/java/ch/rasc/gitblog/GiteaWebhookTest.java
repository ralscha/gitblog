package ch.rasc.gitblog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import ch.rasc.gitblog.service.MainService;
import ch.rasc.gitblog.web.GiteaWebhook;

class GiteaWebhookTest {
	private final AppProperties properties = new AppProperties();
	private final MainService service = mock(MainService.class);
	private final byte[] body = "{\"title\":\"Gr\u00fcezi\"}".getBytes(StandardCharsets.UTF_8);

	@ParameterizedTest
	@CsvSource({
		"X-Gitea-Signature, ea5a5167d458bf1f8f33c9f788fcd6fc4fb3fc4df476cd2b6114e61f418fe918",
		"X-Hub-Signature-256, sha256=ea5a5167d458bf1f8f33c9f788fcd6fc4fb3fc4df476cd2b6114e61f418fe918",
		"X-Hub-Signature, sha1=ee9b007a9722cb40c5bafb267984a27c86a39060"
	})
	void acceptsSignedPayload(String header, String value) throws Exception {
		this.properties.setWebhookSecret("test-key");
		HttpHeaders headers = new HttpHeaders();
		headers.set(header, value);
		new GiteaWebhook(this.properties, this.service).handleWebhook(headers, this.body);
		verify(this.service).setup();
	}

	@Test
	void disabledWebhookSkipsRefresh() {
		this.properties.setWebhookSecret("");
		GiteaWebhook webhook = new GiteaWebhook(this.properties, this.service);
		var error = assertThrows(ResponseStatusException.class,
				() -> webhook.handleWebhook(new HttpHeaders(), this.body));
		assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
		verifyNoInteractions(this.service);
	}
}

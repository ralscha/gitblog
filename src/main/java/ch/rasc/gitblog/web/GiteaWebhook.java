package ch.rasc.gitblog.web;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ch.rasc.gitblog.AppProperties;
import ch.rasc.gitblog.service.MainService;

@RestController
public class GiteaWebhook {
	private final byte[] secret;
	private final MainService mainService;

	public GiteaWebhook(AppProperties appProperties, MainService mainService) {
		String value = appProperties.getWebhookSecret();
		this.secret = StringUtils.hasText(value) ? value.getBytes(StandardCharsets.UTF_8) : null;
		this.mainService = mainService;
	}

	@PostMapping("/webhook")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void handleWebhook(@RequestHeader HttpHeaders headers, @RequestBody byte[] body)
			throws GeneralSecurityException {
		if (this.secret == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND);
		}
		String signature = headers.getFirst("X-Gitea-Signature");
		String algorithm = "HmacSHA256";
		String prefix = "";
		if (signature == null) {
			signature = headers.getFirst("X-Hub-Signature-256");
			prefix = "sha256=";
		}
		if (signature == null) {
			signature = headers.getFirst("X-Hub-Signature");
			algorithm = "HmacSHA1";
			prefix = "sha1=";
		}
		Mac mac = Mac.getInstance(algorithm);
		if (signature == null || !signature.startsWith(prefix)
				|| signature.length() != prefix.length() + 2 * mac.getMacLength()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		byte[] supplied;
		try {
			supplied = HexFormat.of().parseHex(signature, prefix.length(), signature.length());
		}
		catch (IllegalArgumentException ex) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		mac.init(new SecretKeySpec(this.secret, algorithm));
		if (!MessageDigest.isEqual(mac.doFinal(body), supplied)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN);
		}
		this.mainService.setup();
	}
}

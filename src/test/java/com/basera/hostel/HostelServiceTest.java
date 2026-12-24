package com.basera.hostel;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.Test;

class HostelServiceTest {

	@Test
	void recognisesPhotosByContent() {
		assertThat(HostelService.imageType(bytes("\u00ff\u00d8\u00ff\u00e0 rest of the file"))).isEqualTo("jpeg");
		assertThat(HostelService.imageType(bytes("\u0089PNG rest of the file"))).isEqualTo("png");
		assertThat(HostelService.imageType(bytes("RIFF1234WEBPVP8 "))).isEqualTo("webp");
		assertThat(HostelService.imageType(bytes("<svg onload=alert(1)>"))).isNull();
		assertThat(HostelService.imageType(new byte[0])).isNull();
	}

	@Test
	void describesAge() {
		assertThat(HostelView.ago(Duration.ofSeconds(-5))).isEqualTo("just now");
		assertThat(HostelView.ago(Duration.ofMinutes(1))).isEqualTo("1 minute ago");
		assertThat(HostelView.ago(Duration.ofMinutes(125))).isEqualTo("2 hours ago");
		assertThat(HostelView.ago(Duration.ofHours(49))).isEqualTo("2 days ago");
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.ISO_8859_1);
	}

}

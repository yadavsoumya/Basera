package com.basera;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import javax.imageio.ImageIO;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType.LaunchOptions;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.LocatorAssertions.ContainsTextOptions;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.FilePayload;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Uses the Microsoft Edge that comes with Windows, so nothing extra is downloaded. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class FullFlowTest {

	private static final String PASSWORD = "a test password";

	/** Stands in for Supabase Storage: keeps what is PUT and returns it on GET. */
	@DynamicPropertySource
	static void storage(DynamicPropertyRegistry properties) throws IOException {
		Map<String, byte[]> files = new ConcurrentHashMap<>();
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			String path = exchange.getRequestURI().getPath();
			byte[] sent = exchange.getRequestBody().readAllBytes();
			if (exchange.getRequestMethod().equals("PUT")) {
				files.put(path, sent);
			}
			byte[] reply = exchange.getRequestMethod().equals("GET") ? files.get(path) : new byte[0];
			exchange.sendResponseHeaders(200, reply.length == 0 ? -1 : reply.length);
			exchange.getResponseBody().write(reply);
			exchange.close();
		});
		server.start();
		properties.add("basera.storage.endpoint", () -> "http://127.0.0.1:" + server.getAddress().getPort());
		properties.add("basera.storage.region", () -> "ap-south-1");
		properties.add("basera.storage.access-key", () -> "test");
		properties.add("basera.storage.secret-key", () -> "test");
	}

	@LocalServerPort
	int port;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder encoder;

	TestData data;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc);
		data.clean();
		data.college();
		data.user("admin", "ADMIN", encoder.encode(PASSWORD));
	}

	@AfterEach
	void cleanUp() {
		data.clean();
	}

	@Test
	void ownerListsAdminApprovesStudentSeesLiveCount() throws IOException {
		try (Playwright playwright = Playwright
			.create(new Playwright.CreateOptions().setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
				Browser browser = playwright.chromium().launch(new LaunchOptions().setChannel("msedge"))) {
			Page owner = open(browser, "/register");
			owner.getByLabel("I own a hostel.").check();
			owner.getByLabel("Email").fill("asha@basera.test");
			owner.getByLabel("Password").fill(PASSWORD);
			click(owner, "Create account");
			logIn(owner, "asha@basera.test");
			owner.getByText("Add a hostel").click();
			owner.getByLabel("Hostel name").fill("Harbour House");
			owner.getByLabel("Phone students can call").fill("98765 43210");
			owner.getByLabel("Address").fill("1 Sea Road");
			owner.getByLabel("For", new Page.GetByLabelOptions().setExact(true)).selectOption("Girls");
			owner.locator("#pin-map").click();
			assertThat(owner.getByLabel("Latitude")).not().hasValue("");
			owner.getByLabel("Latitude").fill("-45.001");
			owner.getByLabel("Longitude").fill("-130.001");
			click(owner, "Save details");
			owner.locator("#new-sharing").fill("2");
			owner.locator("#new-rent").fill("9000");
			owner.locator("#new-total").fill("10");
			owner.locator("#new-free").fill("4");
			click(owner, "Add");
			assertThat(owner.getByText("Room type added.")).isVisible();

			owner.locator("#photo").setInputFiles(new FilePayload("big.jpg", "image/jpeg", bigPhoto()));
			owner.waitForFunction("document.getElementById('photo').files[0].name === 'photo.jpg'");
			click(owner, "Upload");
			assertThat(owner.getByText("Photo added.")).isVisible();

			Page admin = open(browser, "/login");
			logIn(admin, "admin@basera.test");
			click(admin, "Approve Harbour House");
			assertThat(admin.getByText("Hostel approved.")).isVisible();

			Page student = open(browser, "/");
			student.getByLabel("College").selectOption("Pacific College, Basera Test");
			click(student, "Find hostels");
			assertThat(student.locator("#results-map .leaflet-marker-icon")).hasCount(1);
			student.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Harbour House")).first().click();
			assertThat(student.locator("#beds")).containsText("4 of 10 free");
			student.locator("img.photo").scrollIntoViewIfNeeded();
			student.waitForFunction("document.querySelector('img.photo').naturalWidth === 1600");

			owner.getByText("Back to my hostels").click();
			click(owner, "One fewer free bed, 2 beds per room");
			assertThat(owner.locator(".bed-count")).hasText("3");
			assertThat(student.locator("#beds")).containsText("3 of 10 free", new ContainsTextOptions().setTimeout(20_000));
		}
	}

	/** Random dots compress badly, so this is over the 4 MB limit until the browser shrinks it. */
	private static byte[] bigPhoto() throws IOException {
		BufferedImage image = new BufferedImage(4000, 3000, BufferedImage.TYPE_INT_RGB);
		Random random = new Random(1);
		for (int y = 0; y < 3000; y++) {
			for (int x = 0; x < 4000; x++) {
				image.setRGB(x, y, random.nextInt());
			}
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", out);
		Assertions.assertTrue(out.size() > 4 * 1024 * 1024);
		return out.toByteArray();
	}

	private Page open(Browser browser, String path) {
		Page page = browser.newContext(new Browser.NewContextOptions().setViewportSize(375, 812)).newPage();
		page.setDefaultTimeout(10_000);
		page.navigate("http://localhost:" + port + path);
		return page;
	}

	private static void logIn(Page page, String email) {
		page.getByLabel("Email").fill(email);
		page.getByLabel("Password").fill(PASSWORD);
		// People double click, so this must work too.
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Log in").setExact(true)).dblclick();
	}

	private static void click(Page page, String button) {
		page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName(button).setExact(true)).click();
	}

}

package com.basera;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
class BaseraApplicationTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Autowired
	PasswordEncoder encoder;

	@MockitoBean
	JavaMailSender mail;

	TestData data;

	long owner;

	@BeforeEach
	void setUp() {
		data = new TestData(jdbc);
		data.clean();
		owner = data.user("owner", "OWNER", "!");
	}

	@AfterEach
	void cleanUp() {
		data.clean();
	}

	@Test
	void searchShowsApprovedHostelsInRangeNearestFirst() throws Exception {
		data.room(data.hostel(owner, "Second", "BOYS", 0.02, "APPROVED"), 2, 8000, 10, 1, 1);
		data.room(data.hostel(owner, "First", "GIRLS", -0.01, "APPROVED"), 2, 9000, 10, 1, 1);
		data.room(data.hostel(owner, "TooFar", "BOYS", 0.04, "APPROVED"), 2, 8000, 10, 1, 1);
		data.room(data.hostel(owner, "NotApproved", "BOYS", 0, "PENDING"), 2, 8000, 10, 1, 1);

		String page = search("");
		assertThat(page).contains("1.1 km away", "2.2 km away").doesNotContain("TooFar", "NotApproved");
		assertThat(page.indexOf("First")).isLessThan(page.indexOf("Second"));
		assertThat(search("&km=5")).contains("TooFar");
		assertThat(search("&gender=GIRLS")).contains("First").doesNotContain("Second");
		assertThat(search("&maxRent=8500")).contains("Second").doesNotContain("First");
		assertThat(search("&sharing=3")).contains("No places on Basera match").doesNotContain("More places on the map");
		assertThat(search("")).contains("More places on the map");
		mvc.perform(get("/search?lat=-45&lng=-130")).andExpect(content().string(containsString("First")));
		mvc.perform(get("/search?lat=500&lng=0")).andExpect(content().string(containsString("Check the filters")));
		mvc.perform(get("/search?lat=x")).andExpect(redirectedUrl("/"));
		mvc.perform(get("/search")).andExpect(redirectedUrl("/"));
	}

	@Test
	void visitorsChooseHostelHotelOrFlat() throws Exception {
		data.room(data.hostel(owner, "Plain", "BOYS", 0, "APPROVED"), 2, 8000, 10, 1, 1);
		mvc.perform(asOwner(details(post("/owner/hostels/new"), "Grand", "1 Sea Road")));
		long hotel = jdbc.sql("update hostels set status = 'APPROVED' where name = 'Grand' returning id").query(Long.class).single();
		data.room(hotel, 2, 1500, 10, 1, 1);

		assertThat(search("&km=5&maxRent=&gender=&sharing=&freeOnly=")).contains("Plain", "8,000 a month", "Grand", "1,500 a night",
				"data-color=\"#d0342c\"", "data-color=\"#1f66c1\"");
		assertThat(search("&type=HOTEL")).contains("Hotels nearby", "Grand").doesNotContain("Plain");
		assertThat(search("&type=HOSTEL")).contains("Plain").doesNotContain("Grand");
		assertThat(search("&type=FLAT")).contains("No flats on Basera match");

		// What was approved as a hotel must not turn into a flat unseen.
		mvc.perform(asOwner(post("/owner/hostels/" + hotel).param("name", "Grand").param("address", "1 Sea Road").param("type", "FLAT")
			.param("gender", "BOYS").param("phone", "+91 98765 43210").param("latitude", "-45").param("longitude", "-130")));
		mvc.perform(get("/hostels/" + hotel)).andExpect(status().isNotFound());
	}

	@Test
	void oldCountsAreNeverShownAsFact() throws Exception {
		long hostel = data.hostel(owner, "Stale", "COED", 0, "APPROVED");
		long room = data.room(hostel, 2, 8000, 10, 7, 49);
		mvc.perform(get("/hostels/" + hostel + "/beds"))
			.andExpect(content().string(containsString("Call to confirm")))
			.andExpect(content().string(not(containsString("7 of 10"))))
			.andExpect(content().string(not(containsString("bed-free"))))
			.andExpect(content().string(not(containsString("<html"))));
		assertThat(search("")).contains("Call to confirm beds");
		assertThat(search("&freeOnly=true")).doesNotContain("Stale");

		mvc.perform(asOwner(post("/owner/rooms/" + room + "/beds").param("change", "0")));
		mvc.perform(get("/hostels/" + hostel + "/beds")).andExpect(content().string(containsString("7 of 10")));
		assertThat(search("&freeOnly=true")).contains("Stale", "<strong>7</strong> <span>beds free</span>");
	}

	@Test
	void bedCountStaysBetweenZeroAndTotal() throws Exception {
		long hostel = data.hostel(owner, "Beds", "BOYS", 0, "APPROVED");
		long room = data.room(hostel, 2, 8000, 2, 1, 1);
		change(room, "-1");
		assertThat(free(room)).isZero();
		mvc.perform(asOwner(post("/owner/rooms/" + room + "/beds").param("change", "-1")))
			.andExpect(flash().attributeExists("error"));
		assertThat(free(room)).isZero();
		change(room, "1");
		change(room, "1");
		change(room, "1");
		assertThat(free(room)).isEqualTo(2);
		mvc.perform(asOwner(post("/owner/rooms/" + room + "/beds").param("change", "5")))
			.andExpect(status().isBadRequest());

		mvc.perform(asOwner(post("/owner/hostels/" + hostel + "/rooms/" + room).param("sharing", "2")
			.param("monthlyRent", "8000")
			.param("totalBeds", "1")));
		assertThat(free(room)).isEqualTo(1);
		assertThatThrownBy(() -> jdbc.sql("update room_types set available_beds = 9 where id = " + room).update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void ownersCannotTouchEachOthersHostels() throws Exception {
		long hostel = data.hostel(owner, "Mine", "BOYS", 0, "PENDING");
		long room = data.room(hostel, 2, 8000, 10, 5, 1);
		long photo = photo(hostel);
		RequestPostProcessor other = user(String.valueOf(data.user("other", "OWNER", "!"))).roles("OWNER");
		String url = "/owner/hostels/" + hostel;

		mvc.perform(get(url).with(other)).andExpect(status().isNotFound());
		mvc.perform(details(post(url), "Stolen", "1 Sea Road").with(other).with(csrf())).andExpect(status().isNotFound());
		mvc.perform(post("/owner/rooms/" + room + "/beds").param("change", "-1").with(other).with(csrf()))
			.andExpect(status().isNotFound());
		mvc.perform(roomParams(post(url + "/rooms")).with(other).with(csrf())).andExpect(status().isNotFound());
		mvc.perform(roomParams(post(url + "/rooms/" + room)).with(other).with(csrf())).andExpect(status().isNotFound());
		mvc.perform(post(url + "/rooms/" + room + "/delete").with(other).with(csrf())).andExpect(status().isNotFound());
		mvc.perform(multipart(url + "/photos").file("photo", new byte[20]).with(other).with(csrf()))
			.andExpect(status().isNotFound());
		mvc.perform(post(url + "/photos/" + photo + "/delete").with(other).with(csrf())).andExpect(status().isNotFound());
		mvc.perform(get("/photos/" + photo).with(other)).andExpect(status().isNotFound());
		assertThat(free(room)).isEqualTo(5);

		mvc.perform(get("/admin").with(other)).andExpect(status().isForbidden());
		mvc.perform(post("/admin/hostels/" + hostel).param("version", "0").param("approve", "true").with(other).with(csrf()))
			.andExpect(status().isForbidden());
		mvc.perform(get("/owner")).andExpect(status().is3xxRedirection());
		mvc.perform(asOwner(post("/owner/rooms/" + room + "/beds").param("change", "1")).with(csrf().useInvalidToken()))
			.andExpect(status().isForbidden());
	}

	@Test
	void hostelIsPublicOnlyAfterApproval() throws Exception {
		RequestPostProcessor admin = user(String.valueOf(data.user("admin", "ADMIN", "!"))).roles("ADMIN");
		mvc.perform(asOwner(details(post("/owner/hostels/new"), "Fresh", "1 Sea Road").param("status", "APPROVED")))
			.andExpect(status().is3xxRedirection());
		long hostel = jdbc.sql("select id from hostels where name = 'Fresh'").query(Long.class).single();
		mvc.perform(asOwner(roomParams(post("/owner/hostels/" + hostel + "/rooms"))));
		long photo = photo(hostel);
		for (String url : new String[] { "/hostels/" + hostel, "/hostels/" + hostel + "/beds", "/photos/" + photo }) {
			mvc.perform(get(url)).andExpect(status().isNotFound());
		}
		mvc.perform(get("/admin").with(admin)).andExpect(content().string(containsString("Fresh")));

		// The owner edits after the admin opened the page, so the old approval must not count.
		mvc.perform(asOwner(details(post("/owner/hostels/" + hostel), "Fresh", "2 Sea Road")));
		mvc.perform(decide(hostel, 0).with(admin)).andExpect(flash().attributeExists("error"));
		mvc.perform(get("/hostels/" + hostel)).andExpect(status().isNotFound());
		mvc.perform(decide(hostel, 1).with(admin)).andExpect(flash().attributeExists("message"));
		mvc.perform(get("/hostels/" + hostel)).andExpect(status().isOk()).andExpect(content().string(containsString("Fresh")));

		mvc.perform(asOwner(details(post("/owner/hostels/" + hostel), "Fresh", "2 Sea Road").param("amenities", "Gym")));
		mvc.perform(get("/hostels/" + hostel)).andExpect(content().string(containsString("Gym")));
		mvc.perform(asOwner(details(post("/owner/hostels/" + hostel), "Renamed", "2 Sea Road")));
		mvc.perform(get("/hostels/" + hostel)).andExpect(status().isNotFound());
	}

	@Test
	void signUpNeverCreatesAnAdmin() throws Exception {
		MockHttpServletRequestBuilder form = post("/register").param("email", "New@Basera.test")
			.param("password", "long enough")
			.param("role", "ADMIN")
			.param("owner", "true")
			.with(csrf());
		mvc.perform(form).andExpect(redirectedUrl("/login?registered"));
		assertThat(jdbc.sql("select role from users where email = 'new@basera.test'").query(String.class).single())
			.isEqualTo("OWNER");
		mvc.perform(form).andExpect(content().string(containsString("already has an account")));
		mvc.perform(post("/register").param("email", "x").param("password", "short").with(csrf()))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Use at least 8 characters")));
	}

	@Test
	void studentsSaveHostels() throws Exception {
		mvc.perform(post("/register").param("email", "student@basera.test").param("password", "long enough").with(csrf()))
			.andExpect(redirectedUrl("/login?registered"));
		String id = jdbc.sql("select id from users where email = 'student@basera.test' and role = 'STUDENT'")
			.query(String.class)
			.single();
		RequestPostProcessor student = user(id).roles("STUDENT");
		RequestPostProcessor other = user(String.valueOf(data.user("other", "STUDENT", "!"))).roles("STUDENT");
		long hostel = data.hostel(owner, "Kept", "BOYS", 0, "APPROVED");
		data.room(hostel, 2, 8000, 10, 5, 1);
		long hidden = data.hostel(owner, "Hidden", "BOYS", 0, "PENDING");
		String url = "/hostels/" + hostel;

		mvc.perform(get(url)).andExpect(content().string(containsString("Log in to save")));
		mvc.perform(get(url + "/login")).andExpect(redirectedUrl("/login"));
		mvc.perform(post(url + "/save").param("saved", "true").with(csrf())).andExpect(redirectedUrl("/login"));
		for (long target : new long[] { hostel, hostel, hidden }) {
			mvc.perform(post("/hostels/" + target + "/save").param("saved", "true").with(student).with(csrf()))
				.andExpect(redirectedUrl("/hostels/" + target));
		}
		mvc.perform(get(url).with(student)).andExpect(content().string(containsString("Remove from saved")));
		mvc.perform(get("/saved").with(student))
			.andExpect(content().string(containsString("5 of 10 free")))
			.andExpect(content().string(not(containsString("Hidden"))));
		mvc.perform(get("/saved").with(other)).andExpect(content().string(containsString("Nothing saved yet")));

		jdbc.sql("update hostels set status = 'REJECTED' where id = " + hostel).update();
		mvc.perform(get("/saved").with(student)).andExpect(content().string(containsString("Nothing saved yet")));
		jdbc.sql("update hostels set status = 'APPROVED' where id = " + hostel).update();
		mvc.perform(post(url + "/save").param("saved", "false").with(student).with(csrf()));
		mvc.perform(get("/saved").with(student)).andExpect(content().string(containsString("Nothing saved yet")));

		mvc.perform(get("/account").with(student)).andExpect(redirectedUrl("/saved"));
		mvc.perform(get("/owner").with(student)).andExpect(status().isForbidden());
		mvc.perform(get("/admin").with(student)).andExpect(status().isForbidden());
	}

	@Test
	void bookingNeedsAnAccountAndTakesOneBed() throws Exception {
		long hostel = data.hostel(owner, "Booked", "BOYS", 0, "APPROVED");
		long room = data.room(hostel, 2, 8000, 10, 1, 1);
		long hidden = data.hostel(owner, "Hidden", "BOYS", 0, "PENDING");
		long hiddenRoom = data.room(hidden, 2, 8000, 10, 5, 1);
		RequestPostProcessor student = user(String.valueOf(data.user("student", "STUDENT", "!"))).roles("STUDENT");
		RequestPostProcessor second = user(String.valueOf(data.user("second", "STUDENT", "!"))).roles("STUDENT");
		RequestPostProcessor other = user(String.valueOf(data.user("other", "OWNER", "!"))).roles("OWNER");
		String url = "/hostels/" + hostel + "/rooms/" + room + "/book";

		mvc.perform(get("/hostels/" + hostel)).andExpect(content().string(containsString("Book a bed")));
		mvc.perform(asOwner(get("/hostels/" + hostel))).andExpect(content().string(not(containsString("Book a bed"))));
		mvc.perform(get(url)).andExpect(redirectedUrl("/login"));
		mvc.perform(book(url)).andExpect(redirectedUrl("/login"));
		mvc.perform(asOwner(book(url))).andExpect(status().isForbidden());
		mvc.perform(book("/hostels/" + hidden + "/rooms/" + hiddenRoom + "/book").with(student)).andExpect(status().isNotFound());
		mvc.perform(book("/hostels/" + hostel + "/rooms/" + hiddenRoom + "/book").with(student)).andExpect(status().isNotFound());
		mvc.perform(post(url).param("name", " ").param("phone", "x").with(student).with(csrf()))
			.andExpect(content().string(containsString("Enter your name")));

		mvc.perform(book(url).with(student)).andExpect(flash().attributeExists("message"));
		mvc.perform(book(url).with(student)).andExpect(flash().attributeExists("error"));
		mvc.perform(book(url).with(second)).andExpect(flash().attributeExists("message"));
		assertThat(free(room)).isEqualTo(1);
		long first = booking("student");
		long last = booking("second");

		mvc.perform(post("/bookings/" + first + "/cancel").with(second).with(csrf()));
		mvc.perform(get("/owner").with(other)).andExpect(content().string(not(containsString("Ravi"))));
		mvc.perform(decideBooking(first).with(other)).andExpect(flash().attributeExists("error"));
		mvc.perform(asOwner(get("/owner"))).andExpect(content().string(containsString("Ravi")));
		mvc.perform(asOwner(decideBooking(first))).andExpect(flash().attributeExists("message"));
		mvc.perform(asOwner(decideBooking(first))).andExpect(flash().attributeExists("error"));
		assertThat(free(room)).isZero();
		mvc.perform(asOwner(decideBooking(last))).andExpect(flash().attributeExists("error"));
		assertThat(free(room)).isZero();

		mvc.perform(get("/saved").with(student)).andExpect(content().string(containsString("Accepted.")));
		mvc.perform(get("/saved").with(second)).andExpect(content().string(containsString("Waiting for the owner")));
		mvc.perform(get("/hostels/" + hostel)).andExpect(content().string(not(containsString("Book a bed"))));
		mvc.perform(get(url).with(student)).andExpect(redirectedUrl("/hostels/" + hostel));
		mvc.perform(post("/bookings/" + last + "/cancel").with(second).with(csrf()));
		mvc.perform(get("/saved").with(second)).andExpect(content().string(containsString("No bookings yet")));
	}

	@Test
	void aStudentCanHaveFiveOpenRequests() throws Exception {
		long hostel = data.hostel(owner, "Many", "BOYS", 0, "APPROVED");
		RequestPostProcessor student = user(String.valueOf(data.user("student", "STUDENT", "!"))).roles("STUDENT");
		for (int i = 1; i <= 6; i++) {
			long room = data.room(hostel, i, 8000, 10, 5, 1);
			mvc.perform(book("/hostels/" + hostel + "/rooms/" + room + "/book").with(student))
				.andExpect(flash().attributeExists(i <= 5 ? "message" : "error"));
		}
	}

	@Test
	void resetLinkWorksOnce() throws Exception {
		data.user("busy", "OWNER", encoder.encode("right password"));
		mvc.perform(login("right password")).andExpect(redirectedUrl("/account"));
		assertThat(sessionsOfBusy()).isEqualTo(1);
		mvc.perform(post("/forgot-password").param("email", "nobody@basera.test").with(csrf()))
			.andExpect(redirectedUrl("/forgot-password?sent"));
		mvc.perform(post("/forgot-password").param("email", "BUSY@basera.test").with(csrf()))
			.andExpect(redirectedUrl("/forgot-password?sent"));
		ArgumentCaptor<SimpleMailMessage> sent = ArgumentCaptor.captor();
		verify(mail, times(1)).send(sent.capture());
		Matcher link = Pattern.compile("token=(\\S+)").matcher(sent.getValue().getText());
		assertThat(link.find()).isTrue();
		String token = link.group(1);

		mvc.perform(get("/reset-password").param("token", token)).andExpect(content().string(containsString(token)));
		mvc.perform(reset("wrong")).andExpect(content().string(containsString("expired")));
		mvc.perform(reset(token)).andExpect(redirectedUrl("/login?reset"));
		mvc.perform(reset(token)).andExpect(content().string(containsString("expired")));
		assertThat(encoder.matches("brand new password",
				jdbc.sql("select password_hash from users where email = 'busy@basera.test'").query(String.class).single()))
			.isTrue();
		assertThat(sessionsOfBusy()).isZero();
	}

	@Test
	void adminEmailTakenByAnOwnerDoesNotStopTheApp(@Autowired ApplicationContext context) throws Exception {
		Object accounts = context.getBean("accountService");
		ReflectionTestUtils.setField(accounts, "adminEmail", "owner@basera.test");
		ReflectionTestUtils.setField(accounts, "adminPassword", "long enough");
		((ApplicationRunner) accounts).run(null);
		assertThat(jdbc.sql("select role from users where id = " + owner).query(String.class).single()).isEqualTo("OWNER");
	}

	@Test
	<S extends Session> void twoRequestsCanSaveTheSameSessionAtOnce(@Autowired SessionRepository<S> sessions) {
		S created = sessions.createSession();
		sessions.save(created);
		S first = sessions.findById(created.getId());
		S second = sessions.findById(created.getId());
		first.setAttribute("token", "first");
		second.setAttribute("token", "second");
		sessions.save(first);
		sessions.save(second);
		assertThat(sessions.findById(created.getId()).<String>getAttribute("token")).isEqualTo("second");
	}

	@Test
	void repeatedLoginsAreStopped() throws Exception {
		data.user("busy", "OWNER", encoder.encode("right password"));
		for (int i = 0; i < 10; i++) {
			mvc.perform(login("wrong password")).andExpect(redirectedUrl("/login?error"));
		}
		mvc.perform(login("right password")).andExpect(redirectedUrl("/login?limited"));
	}

	@Test
	void everyPageRenders() throws Exception {
		long hostel = data.hostel(owner, "Page", "BOYS", 0, "REJECTED");
		data.room(hostel, 1, 8000, 10, 5, 60);
		photo(hostel);
		mvc.perform(get("/").header("x-vercel-ip-latitude", "20.27").header("x-vercel-ip-longitude", "85.84"))
			.andExpect(content().string(containsString("/search?lat=20.27&amp;lng=85.84&amp;km=20")));
		for (String url : new String[] { "/", "/login", "/register", "/forgot-password", "/webjars/bootstrap/css/bootstrap.min.css",
				"/webjars/leaflet/leaflet.js", "/map.js", "/beds.js", "/basera.css", "/room.svg" }) {
			mvc.perform(get(url)).andExpect(status().isOk());
		}
		for (String url : new String[] { "/owner", "/owner/hostels/new", "/owner/hostels/" + hostel }) {
			mvc.perform(asOwner(get(url))).andExpect(status().isOk());
		}
		mvc.perform(asOwner(details(post("/owner/hostels/" + hostel), "", "x"))).andExpect(status().isOk());
		mvc.perform(asOwner(post("/owner/hostels/new").param("latitude", "x"))).andExpect(status().isOk());
	}

	private String search(String filters) throws Exception {
		return mvc.perform(get("/search?lat=" + TestData.LAT + "&lng=" + TestData.LNG + filters))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
	}

	private MockHttpServletRequestBuilder asOwner(MockHttpServletRequestBuilder request) {
		return request.with(user(String.valueOf(owner)).roles("OWNER")).with(csrf());
	}

	private void change(long room, String by) throws Exception {
		mvc.perform(asOwner(post("/owner/rooms/" + room + "/beds").param("change", by)))
			.andExpect(redirectedUrl("/owner#room-" + room));
	}

	private int free(long room) {
		return jdbc.sql("select available_beds from room_types where id = " + room).query(Integer.class).single();
	}

	private long booking(String student) {
		return jdbc.sql("select b.id from bookings b join users u on u.id = b.user_id where u.email = :email")
			.param("email", student + "@basera.test")
			.query(Long.class)
			.single();
	}

	private static MockHttpServletRequestBuilder book(String url) {
		return post(url).param("name", "Ravi").param("phone", "98765 43210").with(csrf());
	}

	private static MockHttpServletRequestBuilder decideBooking(long id) {
		return post("/owner/bookings/" + id).param("accept", "true").with(csrf());
	}

	private int sessionsOfBusy() {
		return jdbc.sql("""
				select count(*) from spring_session s join users u on s.principal_name = u.id::text
				where u.email = 'busy@basera.test' and s.max_inactive_interval = 30 * 24 * 60 * 60
				""").query(Integer.class).single();
	}

	private long photo(long hostel) {
		return jdbc.sql("insert into hostel_photos (hostel_id, path) values (:id, :path) returning id")
			.param("id", hostel)
			.param("path", hostel + "/test.png")
			.query(Long.class)
			.single();
	}

	private static MockHttpServletRequestBuilder details(MockHttpServletRequestBuilder request, String name, String address) {
		return request.param("name", name)
			.param("address", address)
			.param("type", "HOTEL")
			.param("gender", "BOYS")
			.param("phone", "+91 98765 43210")
			.param("latitude", "-45")
			.param("longitude", "-130");
	}

	private static MockHttpServletRequestBuilder roomParams(MockHttpServletRequestBuilder request) {
		return request.param("sharing", "2").param("monthlyRent", "7000").param("totalBeds", "4").param("availableBeds", "2");
	}

	private static MockHttpServletRequestBuilder decide(long hostel, int version) {
		return post("/admin/hostels/" + hostel).param("version", String.valueOf(version)).param("approve", "true").with(csrf());
	}

	private static MockHttpServletRequestBuilder reset(String token) {
		return post("/reset-password").param("token", token).param("password", "brand new password").with(csrf());
	}

	private static MockHttpServletRequestBuilder login(String password) {
		return post("/login").param("username", "busy@basera.test").param("password", password).with(csrf());
	}

}

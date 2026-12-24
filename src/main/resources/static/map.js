// Search map, draggable hostel pin, "use my location" and photo shrinking.
function createMap(element, latitude, longitude, zoom) {
	const map = L.map(element).setView([latitude, longitude], zoom);
	L.tileLayer(element.dataset.tiles, {
		maxZoom: 19,
		attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
	}).addTo(map);
	return map;
}

const results = document.getElementById("results-map");
if (results) {
	const centre = [Number(results.dataset.lat), Number(results.dataset.lng)];
	const map = createMap(results, ...centre, 14);
	L.circleMarker(centre, { radius: 9, color: "#b3261e" }).bindTooltip(results.dataset.place).addTo(map);
	const points = [centre];
	for (const item of document.querySelectorAll("[data-hostel]")) {
		const point = [Number(item.dataset.lat), Number(item.dataset.lng)];
		// A DOM node, not a string, so a hostel's name can never run as HTML.
		const link = document.createElement("a");
		link.href = item.dataset.hostel;
		link.textContent = item.dataset.name;
		L.marker(point, { alt: item.dataset.name }).bindPopup(link).addTo(map);
		points.push(point);
	}
	if (points.length > 1) map.fitBounds(points, { padding: [30, 30] });
}

const pinMap = document.getElementById("pin-map");
if (pinMap) {
	const latitude = document.getElementById("latitude");
	const longitude = document.getElementById("longitude");
	const placed = latitude.value !== "" && longitude.value !== "";
	const start = placed ? [Number(latitude.value), Number(longitude.value)] : [22.6, 79];
	const map = createMap(pinMap, ...start, placed ? 16 : 4);
	const pin = L.marker(start, { draggable: true, alt: "Hostel location" });
	if (placed) pin.addTo(map);

	const save = (point) => {
		latitude.value = point.lat.toFixed(6);
		longitude.value = point.lng.toFixed(6);
	};
	pin.on("dragend", () => save(pin.getLatLng().wrap()));
	map.on("click", (event) => {
		pin.setLatLng(event.latlng).addTo(map);
		save(event.latlng.wrap());
	});
	const typed = () => {
		if (latitude.value === "" || longitude.value === "" || !latitude.validity.valid || !longitude.validity.valid) return;
		const point = [Number(latitude.value), Number(longitude.value)];
		pin.setLatLng(point).addTo(map);
		map.setView(point, 16);
	};
	latitude.addEventListener("change", typed);
	longitude.addEventListener("change", typed);
	document.getElementById("locate").addEventListener("click", () => locate((point) => {
		latitude.value = point.latitude.toFixed(6);
		longitude.value = point.longitude.toFixed(6);
		typed();
	}));
}

const nearMe = document.getElementById("near-me");
if (nearMe) {
	nearMe.addEventListener("click", () => locate((point) => {
		// Three decimals is about 100 metres: enough to search, without putting an exact address in the link.
		location.href = `/search?lat=${point.latitude.toFixed(3)}&lng=${point.longitude.toFixed(3)}`;
	}));
}

function locate(found) {
	const message = document.getElementById("location-message");
	message.textContent = "Finding your location…";
	const failed = () => { message.textContent = "Could not get your location. Allow location access and try again."; };
	if (!navigator.geolocation) return failed();
	navigator.geolocation.getCurrentPosition(({ coords }) => {
		message.textContent = "";
		found(coords);
	}, failed, { timeout: 10000 });
}

// Every student downloads these photos, so they are made smaller before upload.
async function shrink(file) {
	const image = await createImageBitmap(file);
	const scale = Math.min(1, 1600 / Math.max(image.width, image.height));
	const canvas = document.createElement("canvas");
	canvas.width = Math.round(image.width * scale);
	canvas.height = Math.round(image.height * scale);
	canvas.getContext("2d").drawImage(image, 0, 0, canvas.width, canvas.height);
	return new Promise((resolve, reject) => {
		canvas.toBlob((blob) => blob ? resolve(blob) : reject(), "image/jpeg", 0.8);
	});
}

const photo = document.getElementById("photo");
if (photo) {
	photo.addEventListener("change", async () => {
		const original = photo.files[0];
		photo.setCustomValidity(original ? "Still preparing the photo. Try again in a moment." : "");
		if (!original) return;
		const small = await shrink(original).catch(() => original);
		if (photo.files[0] !== original) return; // another photo was chosen meanwhile
		if (small.size < original.size) {
			const files = new DataTransfer();
			files.items.add(new File([small], "photo.jpg", { type: small.type }));
			photo.files = files.files;
		}
		const tooBig = photo.files[0].size > 4 * 1024 * 1024;
		photo.setCustomValidity(tooBig ? "Choose a photo smaller than 4 MB." : "");
		photo.reportValidity();
	});
}

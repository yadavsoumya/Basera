// Keeps the bed counts on a hostel page current.
const beds = document.getElementById("beds");
const problem = document.getElementById("beds-problem");

async function refresh() {
	if (document.hidden) return;
	try {
		const response = await fetch(beds.dataset.url);
		if (!response.ok) throw new Error(response.status);
		const before = new Map([...beds.querySelectorAll("[data-room]")].map((room) => [room.dataset.room, room.dataset.free]));
		const html = await response.text();
		const focused = beds.contains(document.activeElement) && document.activeElement.id;
		beds.innerHTML = html;
		if (focused) document.getElementById(focused)?.focus({ preventScroll: true });
		for (const room of beds.querySelectorAll("[data-room]")) {
			room.classList.toggle("changed", before.has(room.dataset.room) && before.get(room.dataset.room) !== room.dataset.free);
		}
		problem.hidden = true;
	} catch {
		problem.hidden = false;
	}
}

setInterval(refresh, 15000);
document.addEventListener("visibilitychange", refresh);

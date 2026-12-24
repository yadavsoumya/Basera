package com.basera.hostel;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class HostelService {

	static final int MAX_PHOTOS = 10;

	record Photo(String contentType, byte[] content) {
	}

	private final HostelRepository hostels;

	private final RoomTypeRepository rooms;

	private final HostelPhotoRepository photos;

	private final PhotoStorage storage;

	private final JdbcClient jdbc;

	HostelService(HostelRepository hostels, RoomTypeRepository rooms, HostelPhotoRepository photos,
			PhotoStorage storage, JdbcClient jdbc) {
		this.hostels = hostels;
		this.rooms = rooms;
		this.photos = photos;
		this.storage = storage;
		this.jdbc = jdbc;
	}

	@Transactional(readOnly = true)
	HostelView publicHostel(Long id) {
		return HostelView.of(hostels.findByIdAndStatus(id, Hostel.Status.APPROVED).orElseThrow(this::notFound));
	}

	@Transactional(readOnly = true)
	List<HostelView> ownedBy(Long ownerId) {
		return hostels.findByOwnerIdOrderByName(ownerId).stream().map(HostelView::of).toList();
	}

	@Transactional(readOnly = true)
	HostelView owned(Long ownerId, Long id) {
		return HostelView.of(find(ownerId, id));
	}

	@Transactional(readOnly = true)
	List<HostelView> pending() {
		return hostels.findByStatusOrderById(Hostel.Status.PENDING).stream().map(HostelView::of).toList();
	}

	Long create(Long ownerId, HostelForm form) {
		return hostels.save(new Hostel(ownerId, form)).id;
	}

	@Transactional
	void update(Long ownerId, Long id, HostelForm form) {
		find(ownerId, id).apply(form);
	}

	/** Returns false if the hostel changed after the admin opened the page, so nobody approves details they never saw. */
	@Transactional
	boolean decide(Long id, int version, boolean approve) {
		Hostel hostel = hostels.findById(id).orElseThrow(this::notFound);
		if (hostel.version != version || hostel.status != Hostel.Status.PENDING) {
			return false;
		}
		hostel.status = approve ? Hostel.Status.APPROVED : Hostel.Status.REJECTED;
		return true;
	}

	@Transactional
	void addRoom(Long ownerId, Long hostelId, RoomForm form) {
		rooms.save(new RoomType(find(ownerId, hostelId), form));
	}

	void updateRoom(Long ownerId, Long roomId, RoomForm form) {
		int changed = jdbc.sql("""
				update room_types r set sharing = :sharing, monthly_rent = :rent, total_beds = :total,
					available_beds = least(r.available_beds, :total)
				from hostels h where h.id = r.hostel_id and h.owner_id = :owner and r.id = :room
				""")
			.param("sharing", form.sharing())
			.param("rent", form.monthlyRent())
			.param("total", form.totalBeds())
			.param("owner", ownerId)
			.param("room", roomId)
			.update();
		if (changed == 0) {
			throw notFound();
		}
	}

	void deleteRoom(Long ownerId, Long roomId) {
		int changed = jdbc.sql("""
				delete from room_types r using hostels h
				where h.id = r.hostel_id and h.owner_id = :owner and r.id = :room
				""").param("owner", ownerId).param("room", roomId).update();
		if (changed == 0) {
			throw notFound();
		}
	}

	/** Adds {@code change} to the free beds and confirms the count. Returns false if there is no room to change it. */
	boolean changeBeds(Long ownerId, Long roomId, int change) {
		int changed = jdbc.sql("""
				update room_types r set available_beds = r.available_beds + :change, confirmed_at = now()
				from hostels h where h.id = r.hostel_id and h.owner_id = :owner and r.id = :room
					and r.available_beds + :change between 0 and r.total_beds
				""").param("change", change).param("owner", ownerId).param("room", roomId).update();
		if (changed == 0 && !ownsRoom(ownerId, roomId)) {
			throw notFound();
		}
		return changed == 1;
	}

	private boolean ownsRoom(Long ownerId, Long roomId) {
		return jdbc.sql("""
				select exists (select 1 from room_types r join hostels h on h.id = r.hostel_id
					where r.id = :room and h.owner_id = :owner)
				""").param("room", roomId).param("owner", ownerId).query(Boolean.class).single();
	}

	/** Returns what went wrong, or null if the photo was saved. */
	String addPhoto(Long ownerId, Long hostelId, byte[] content) {
		Hostel hostel = find(ownerId, hostelId);
		String type = imageType(content);
		if (type == null) {
			return "Choose a JPEG, PNG or WebP photo.";
		}
		if (!storage.isReady()) {
			return "Photo uploads are not set up yet.";
		}
		if (photos.countByHostelId(hostelId) >= MAX_PHOTOS) {
			return "A hostel can have up to " + MAX_PHOTOS + " photos. Delete one first.";
		}
		String path = hostelId + "/" + UUID.randomUUID() + "." + type;
		storage.save(path, "image/" + type, content);
		photos.save(new HostelPhoto(hostel, path));
		return null;
	}

	void deletePhoto(Long ownerId, Long photoId) {
		HostelPhoto photo = photos.findWithHostelById(photoId)
			.filter(p -> p.hostel.ownerId.equals(ownerId))
			.orElseThrow(this::notFound);
		photos.delete(photo);
		storage.delete(photo.path);
	}

	/** Photos of a hostel that is not approved are visible only to its owner and admins. */
	Photo photo(Long photoId, Long userId, boolean admin) {
		HostelPhoto photo = photos.findWithHostelById(photoId)
			.filter(p -> p.hostel.status == Hostel.Status.APPROVED || admin || p.hostel.ownerId.equals(userId))
			.orElseThrow(this::notFound);
		return new Photo("image/" + photo.path.substring(photo.path.lastIndexOf('.') + 1), storage.load(photo.path));
	}

	/** Goes by the file's first bytes, because the name and type a browser sends can be faked. */
	static String imageType(byte[] b) {
		if (b.length > 12) {
			if ((b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff) {
				return "jpeg";
			}
			if ((b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
				return "png";
			}
			if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B'
					&& b[11] == 'P') {
				return "webp";
			}
		}
		return null;
	}

	/** Leaves out hostels that are no longer approved. */
	@Transactional(readOnly = true)
	List<HostelView> savedBy(Long userId) {
		List<Long> ids = jdbc.sql("select hostel_id from saved_hostels where user_id = :user")
			.param("user", userId)
			.query(Long.class)
			.list();
		return hostels.findByIdInAndStatusOrderByName(ids, Hostel.Status.APPROVED).stream().map(HostelView::of).toList();
	}

	boolean isSaved(Long userId, Long hostelId) {
		return jdbc.sql("select exists (select 1 from saved_hostels where user_id = :user and hostel_id = :hostel)")
			.param("user", userId)
			.param("hostel", hostelId)
			.query(Boolean.class)
			.single();
	}

	void setSaved(Long userId, Long hostelId, boolean saved) {
		jdbc.sql(saved ? """
				insert into saved_hostels (user_id, hostel_id)
				select :user, id from hostels where id = :hostel and status = 'APPROVED'
				on conflict do nothing
				""" : "delete from saved_hostels where user_id = :user and hostel_id = :hostel")
			.param("user", userId)
			.param("hostel", hostelId)
			.update();
	}

	private Hostel find(Long ownerId, Long id) {
		return hostels.findByIdAndOwnerId(id, ownerId).orElseThrow(this::notFound);
	}

	private ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND);
	}

}

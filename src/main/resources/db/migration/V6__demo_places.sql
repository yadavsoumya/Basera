-- Made-up places, so that a search in every city shows something. HostelView.demo() knows them by the "(demo)" in the name.
-- To remove them all: delete from users where email = 'demo@basera.invalid'
-- '!' is not a valid BCrypt hash, so nobody can log in as this owner.
insert into users (email, password_hash, role) values ('demo@basera.invalid', '!', 'OWNER');

-- Four of the eight places go to each city, in turn.
insert into hostels (owner_id, name, address, type, gender, phone, amenities, latitude, longitude, status, version)
select u.id, p.name || ' (demo)', 'Near the centre, ' || c.name, p.type, p.gender, '0000000000', p.amenities,
    c.lat + p.north, c.lng + p.east, 'APPROVED', 0
from users u, (values
    (0, 'Agra', 27.177, 78.008),
    (1, 'Ahmedabad', 23.023, 72.571),
    (2, 'Amritsar', 31.634, 74.872),
    (3, 'Bengaluru', 12.972, 77.594),
    (4, 'Bhopal', 23.26, 77.413),
    (5, 'Bhubaneswar', 20.296, 85.825),
    (6, 'Chandigarh', 30.733, 76.779),
    (7, 'Chennai', 13.083, 80.271),
    (8, 'Coimbatore', 11.017, 76.956),
    (9, 'Cuttack', 20.463, 85.883),
    (10, 'Dehradun', 30.317, 78.032),
    (11, 'Delhi', 28.614, 77.209),
    (12, 'Gurugram', 28.459, 77.027),
    (13, 'Guwahati', 26.145, 91.736),
    (14, 'Hyderabad', 17.385, 78.487),
    (15, 'Indore', 22.72, 75.858),
    (16, 'Jaipur', 26.912, 75.787),
    (17, 'Kanpur', 26.45, 80.332),
    (18, 'Kochi', 9.967, 76.287),
    (19, 'Kolkata', 22.573, 88.364),
    (20, 'Kota', 25.214, 75.865),
    (21, 'Lucknow', 26.847, 80.946),
    (22, 'Manipal', 13.352, 74.793),
    (23, 'Mumbai', 19.076, 72.878),
    (24, 'Mysuru', 12.296, 76.639),
    (25, 'Nagpur', 21.146, 79.088),
    (26, 'Noida', 28.57, 77.321),
    (27, 'Patna', 25.594, 85.138),
    (28, 'Prayagraj', 25.436, 81.846),
    (29, 'Pune', 18.52, 73.857),
    (30, 'Raipur', 21.251, 81.63),
    (31, 'Ranchi', 23.344, 85.31),
    (32, 'Rourkela', 22.26, 84.854),
    (33, 'Surat', 21.17, 72.831),
    (34, 'Thiruvananthapuram', 8.524, 76.937),
    (35, 'Varanasi', 25.318, 82.974),
    (36, 'Vellore', 12.917, 79.133),
    (37, 'Visakhapatnam', 17.687, 83.219)
) as c (n, name, lat, lng), (values
    (0, 'Maple House', 'HOSTEL', 'BOYS', 'Wi-Fi, meals, laundry', 0.006, -0.005),
    (1, 'Cedar Boys Hostel', 'HOSTEL', 'BOYS', 'Wi-Fi, gym, study room', 0.005, 0.004),
    (2, 'Jasmine Girls Hostel', 'HOSTEL', 'GIRLS', 'Wi-Fi, meals, 24-hour security', -0.004, -0.007),
    (3, 'Lotus Girls Hostel', 'HOSTEL', 'GIRLS', 'Wi-Fi, laundry, CCTV', -0.005, -0.003),
    (4, 'Campus Stay', 'HOSTEL', 'COED', 'Wi-Fi, study room, canteen', 0.009, 0.001),
    (5, 'Ridge Hotel', 'HOTEL', 'COED', 'Wi-Fi, breakfast, parking', 0.002, -0.009),
    (6, 'Garden Flat', 'FLAT', 'COED', 'Kitchen, balcony, washing machine', -0.001, 0.005),
    (7, 'Banyan Flat', 'FLAT', 'COED', 'Kitchen, lift, parking', 0.008, -0.008)
) as p (n, name, type, gender, amenities, north, east)
where u.email = 'demo@basera.invalid' and (c.n + p.n) % 2 = 0;

-- Counted far in the future, so the 48-hour limit on old counts never hides them. Pages show no time for these.
insert into room_types (hostel_id, sharing, monthly_rent, total_beds, available_beds, confirmed_at)
select h.id, r.sharing, r.rent, r.total, r.free, timestamptz '2100-01-01 00:00+00'
from hostels h join users u on u.id = h.owner_id and u.email = 'demo@basera.invalid' join (values
    ('Maple House', 2, 9500, 20, 3),
    ('Maple House', 3, 7500, 30, 0),
    ('Cedar Boys Hostel', 2, 8500, 24, 6),
    ('Cedar Boys Hostel', 4, 5500, 32, 9),
    ('Jasmine Girls Hostel', 1, 12000, 10, 1),
    ('Jasmine Girls Hostel', 2, 9000, 24, 5),
    ('Lotus Girls Hostel', 2, 8000, 20, 2),
    ('Lotus Girls Hostel', 3, 6500, 30, 7),
    ('Campus Stay', 3, 6000, 45, 8),
    ('Ridge Hotel', 2, 1800, 12, 4),
    ('Garden Flat', 2, 10000, 4, 2),
    ('Banyan Flat', 1, 11000, 3, 1)
) as r (name, sharing, rent, total, free) on h.name = r.name || ' (demo)';

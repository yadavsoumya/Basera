-- Made-up hostels for development. Loaded only with the "dev" profile, and only into an empty database.
-- '!' is not a valid BCrypt hash, so nobody can log in as this owner.
insert into users (email, password_hash, role) values ('owner@sample.invalid', '!', 'OWNER');

insert into hostels (owner_id, name, address, type, gender, phone, amenities, latitude, longitude, status, version)
select u.id, v.name, v.address, v.type, v.gender, '0000000000', v.amenities, v.lat, v.lng, v.status, 0
from users u, (values
    ('Sample Maple House', 'Vijay Nagar, Delhi', 'HOSTEL', 'BOYS', 'Wi-Fi, meals, laundry', 28.6935, 77.2045, 'APPROVED'),
    ('Sample Jasmine Girls Hostel', 'Kamla Nagar, Delhi', 'HOSTEL', 'GIRLS', 'Wi-Fi, meals, 24-hour security', 28.6810, 77.2040, 'APPROVED'),
    ('Sample Campus Stay', 'Mukherjee Nagar, Delhi', 'HOSTEL', 'COED', 'Wi-Fi, study room', 28.7085, 77.2090, 'APPROVED'),
    ('Sample Banyan Hostel', 'Ber Sarai, Delhi', 'HOSTEL', 'BOYS', 'Wi-Fi, gym', 28.5480, 77.1830, 'APPROVED'),
    ('Sample Ridge Hotel', 'Civil Lines, Delhi', 'HOTEL', 'COED', 'Wi-Fi, breakfast', 28.6880, 77.2190, 'APPROVED'),
    ('Sample Garden Flat', 'Hudson Lane, Delhi', 'FLAT', 'COED', 'Kitchen, balcony', 28.6950, 77.2070, 'APPROVED'),
    ('Sample Pending Hostel', 'Roop Nagar, Delhi', 'HOSTEL', 'BOYS', 'Wi-Fi', 28.6850, 77.1990, 'PENDING')
) as v (name, address, type, gender, amenities, lat, lng, status)
where u.email = 'owner@sample.invalid';

insert into room_types (hostel_id, sharing, monthly_rent, total_beds, available_beds, confirmed_at)
select h.id, v.sharing, v.rent, v.total, v.free, now() - v.age::interval
from hostels h join (values
    ('Sample Maple House', 2, 9500, 20, 3, '2 hours'),
    ('Sample Maple House', 3, 7500, 30, 0, '2 hours'),
    ('Sample Jasmine Girls Hostel', 1, 15000, 10, 1, '20 minutes'),
    ('Sample Jasmine Girls Hostel', 2, 11000, 24, 5, '20 minutes'),
    ('Sample Campus Stay', 3, 6500, 45, 8, '5 days'),
    ('Sample Banyan Hostel', 2, 10500, 16, 2, '1 day'),
    ('Sample Ridge Hotel', 2, 1800, 12, 4, '1 hour'),
    ('Sample Garden Flat', 2, 12000, 4, 2, '3 hours'),
    ('Sample Pending Hostel', 2, 8000, 12, 4, '1 hour')
) as v (name, sharing, rent, total, free, age) on v.name = h.name;

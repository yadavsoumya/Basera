create table users (
    id bigint generated always as identity primary key,
    email varchar(254) not null unique check (email = lower(email)),
    password_hash varchar(100) not null,
    role varchar(10) not null check (role in ('STUDENT', 'OWNER', 'ADMIN'))
);

create table colleges (
    id bigint generated always as identity primary key,
    name varchar(150) not null,
    city varchar(100) not null,
    latitude double precision not null check (latitude between -90 and 90),
    longitude double precision not null check (longitude between -180 and 180),
    unique (name, city)
);

create table hostels (
    id bigint generated always as identity primary key,
    owner_id bigint not null references users on delete cascade,
    name varchar(150) not null,
    address varchar(300) not null,
    gender varchar(10) not null check (gender in ('BOYS', 'GIRLS', 'COED')),
    phone varchar(20) not null,
    amenities varchar(500) not null,
    latitude double precision not null check (latitude between -90 and 90),
    longitude double precision not null check (longitude between -180 and 180),
    location extensions.geography(point, 4326) not null generated always as
        (extensions.st_setsrid(extensions.st_makepoint(longitude, latitude), 4326)::extensions.geography) stored,
    status varchar(10) not null check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    version integer not null
);
create index hostels_location_idx on hostels using gist (location);
create index hostels_owner_idx on hostels (owner_id);

create table room_types (
    id bigint generated always as identity primary key,
    hostel_id bigint not null references hostels on delete cascade,
    sharing integer not null check (sharing between 1 and 20),
    monthly_rent integer not null check (monthly_rent > 0),
    total_beds integer not null check (total_beds > 0),
    available_beds integer not null,
    confirmed_at timestamptz not null,
    check (available_beds between 0 and total_beds)
);
create index room_types_hostel_idx on room_types (hostel_id);

create table hostel_photos (
    id bigint generated always as identity primary key,
    hostel_id bigint not null references hostels on delete cascade,
    path varchar(200) not null unique
);
create index hostel_photos_hostel_idx on hostel_photos (hostel_id);

create table saved_hostels (
    user_id bigint not null references users on delete cascade,
    hostel_id bigint not null references hostels on delete cascade,
    primary key (user_id, hostel_id)
);
create index saved_hostels_hostel_idx on saved_hostels (hostel_id);

create table password_reset_tokens (
    token_hash char(64) primary key,
    user_id bigint not null references users on delete cascade,
    expires_at timestamptz not null,
    used_at timestamptz
);
create index password_reset_tokens_user_idx on password_reset_tokens (user_id);

create table auth_attempts (
    key varchar(400) primary key,
    attempts integer not null,
    window_start timestamptz not null
);

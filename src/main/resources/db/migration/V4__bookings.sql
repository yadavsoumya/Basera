create table bookings (
    id bigint generated always as identity primary key,
    user_id bigint not null references users on delete cascade,
    room_type_id bigint not null references room_types on delete cascade,
    name varchar(100) not null,
    phone varchar(20) not null,
    status varchar(10) not null check (status in ('PENDING', 'ACCEPTED', 'DECLINED')),
    created_at timestamptz not null default now()
);
-- One open request per student and room, even after a double click.
create unique index bookings_open_idx on bookings (user_id, room_type_id) where status = 'PENDING';
create index bookings_user_idx on bookings (user_id);
create index bookings_room_type_idx on bookings (room_type_id);
alter table bookings enable row level security;

-- Every listing so far is a hostel.
alter table hostels add column type varchar(10) not null default 'HOSTEL' check (type in ('HOSTEL', 'HOTEL', 'FLAT'));

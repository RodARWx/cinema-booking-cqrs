create table movie_rating (
    id uuid primary key,
    movie_id bigint not null references movie (id),
    customer_id bigint not null references customer (id),
    screening_id bigint not null references screening (id),
    stars integer not null check (stars between 1 and 5),
    rated_at timestamptz not null,
    version bigint not null default 0,
    unique (customer_id, movie_id)
);

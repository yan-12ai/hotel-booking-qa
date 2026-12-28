DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS rooms;

CREATE TABLE rooms (
  id        INT PRIMARY KEY,
  name      VARCHAR(50)   NOT NULL UNIQUE,
  capacity  INT           NOT NULL,
  base_rate DECIMAL(10,2) NOT NULL,
  CONSTRAINT chk_capacity CHECK (capacity > 0),
  CONSTRAINT chk_rate     CHECK (base_rate > 0)
) ENGINE = InnoDB;

CREATE TABLE bookings (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  room_id     INT           NOT NULL,
  guest_name  VARCHAR(100)  NOT NULL,
  email       VARCHAR(120)  NOT NULL,
  guests      INT           NOT NULL,
  check_in    DATE          NOT NULL,
  check_out   DATE          NOT NULL,
  total_price DECIMAL(10,2) NOT NULL,
  status      VARCHAR(10)   NOT NULL DEFAULT 'CONFIRMED',
  CONSTRAINT fk_room    FOREIGN KEY (room_id) REFERENCES rooms (id),
  CONSTRAINT chk_dates  CHECK (check_out > check_in),
  CONSTRAINT chk_guests CHECK (guests > 0),
  CONSTRAINT chk_status CHECK (status IN ('CONFIRMED', 'CANCELLED'))
) ENGINE = InnoDB CHARACTER SET utf8mb4;

CREATE INDEX idx_bookings_room_dates ON bookings (room_id, check_in, check_out);

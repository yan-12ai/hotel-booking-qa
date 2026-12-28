#!/usr/bin/env bash
# Breaks one rule in the app at a time and checks that a test notices.
# Needs MySQL running. Works on a copy, so your code is not changed.
set -u
WORK=$(mktemp -d)
MVN=${MVN:-mvn -q -B}
A=src/main/java/com/hotelqa
caught=0; missed=0

try() { # name | file | text to find | replacement
  rm -rf "$WORK/p"; mkdir "$WORK/p"; cp -r pom.xml src db "$WORK/p"
  sed -i "s/$3/$4/" "$WORK/p/$2"
  if cmp -s "$2" "$WORK/p/$2"; then echo "ERROR   $1: text not found"; exit 1; fi
  if ! (cd "$WORK/p" && $MVN test-compile) > /dev/null 2>&1; then echo "ERROR   $1: does not compile"; exit 1; fi
  if (cd "$WORK/p" && $MVN test "-Dgroups=unit,api,db") > /dev/null 2>&1
  then echo "MISSED  $1"; missed=$((missed+1))
  else echo "CAUGHT  $1"; caught=$((caught+1)); fi
}

try "Busy price starts above 80% instead of at 80%" $A/Pricing.java 'occupancy >= 80' 'occupancy > 80'
try "Quiet price includes 40%"                      $A/Pricing.java 'occupancy < 40' 'occupancy <= 40'
try "Sunday priced as weekend instead of Saturday"  $A/Pricing.java 'DayOfWeek.SATURDAY' 'DayOfWeek.SUNDAY'
try "Long stay starts at 8 nights"                  $A/Pricing.java 'LONG_STAY_NIGHTS = 7' 'LONG_STAY_NIGHTS = 8'
try "Prices round down"                             $A/Pricing.java 'price.setScale(2, RoundingMode.HALF_UP)' 'price.setScale(2, RoundingMode.DOWN)'
try "31-night stays allowed"                        $A/Validation.java 'MAX_NIGHTS = 30' 'MAX_NIGHTS = 31'
try "Guest limit of the room ignored"               $A/BookingService.java 'guests > rs.getInt("capacity")' 'guests > 99'
try "Leaving day blocks the next guest"             $A/BookingService.java 'AND check_in < ? AND check_out > ?""")) {$' 'AND check_in < ? AND check_out >= ?""")) {'
try "Room is not locked while booking"              $A/BookingService.java ' FOR UPDATE")' '")'
try "Cancelled rooms stay hidden in search"         $A/BookingService.java "b.room_id = r.id AND b.status = 'CONFIRMED'" "b.room_id = r.id"
try "Price change is not checked"                   $A/BookingService.java 'expectedPrice != null' 'false'
try "Search ignores room size"                      $A/BookingService.java 'r.capacity >= ?' 'r.capacity >= 0 * ?'

rm -rf "$WORK"
echo "$caught caught, $missed missed"
[ "$missed" -eq 0 ]

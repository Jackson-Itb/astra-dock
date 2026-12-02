package dev.jacksonitb.astradock.schedule;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import earth.terrarium.adastra.common.entities.vehicles.Rocket;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * In-flight rockets. The route lives here, not only on the entity, so a chunk
 * reload can still finish the trip.
 */
public final class Flights extends SavedData {
    private static final String ID = "astra_dock_flights";
    private final Map<UUID, Flight> flights = new HashMap<>();

    public Flights() {
    }

    public static Flights get(MinecraftServer server) {
        ServerLevel overworld = server.getLevel(ServerLevel.OVERWORLD);
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(Flights::new, Flights::load), ID);
    }

    public boolean isEmpty() {
        return flights.isEmpty();
    }

    public Collection<UUID> ids() {
        return new ArrayList<>(flights.keySet());
    }

    public Flight get(UUID id) {
        return flights.get(id);
    }

    public void track(Rocket rocket, String origin, SchedulePlanner.Plan plan) {
        Flight flight = new Flight();
        flight.id = rocket.getUUID();
        flight.dimension = rocket.level().dimension().location().toString();
        flight.x = rocket.blockPosition().getX();
        flight.y = rocket.blockPosition().getY();
        flight.z = rocket.blockPosition().getZ();
        flight.origin = origin;
        flight.destination = plan.destination();
        flight.destDimension = plan.dimension();
        flight.destX = plan.x();
        flight.destY = plan.y();
        flight.destZ = plan.z();
        flight.stops.clear();
        flight.stops.addAll(plan.stops());
        flight.nextCursor = plan.nextCursor();
        flights.put(flight.id, flight);
        setDirty();
    }

    public void rememberFuel(UUID id, String fluidId, long amount) {
        Flight flight = flights.get(id);
        if (flight == null) {
            return;
        }
        flight.fuelId = fluidId == null ? "" : fluidId;
        flight.fuelAmount = Math.max(0L, amount);
        setDirty();
    }

    public void forget(UUID id) {
        if (flights.remove(id) != null) {
            setDirty();
        }
    }

    public void moved(Flight flight, String dimension, int x, int y, int z) {
        flight.dimension = dimension;
        flight.x = x;
        flight.y = y;
        flight.z = z;
    }

    public void dirty() {
        setDirty();
    }

    public static Flights load(CompoundTag tag, HolderLookup.Provider registries) {
        Flights flights = new Flights();
        ListTag list = tag.getList("Flights", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag row = list.getCompound(i);
            if (!row.hasUUID("Rocket")) {
                continue;
            }
            Flight flight = new Flight();
            flight.id = row.getUUID("Rocket");
            flight.dimension = row.getString("Dimension");
            flight.x = row.getInt("X");
            flight.y = row.getInt("Y");
            flight.z = row.getInt("Z");
            flight.origin = row.getString("Origin");
            flight.destination = row.getString("Destination");
            flight.destDimension = row.getString("DestDimension");
            flight.destX = row.getInt("DestX");
            flight.destY = row.getInt("DestY");
            flight.destZ = row.getInt("DestZ");
            flight.nextCursor = row.getInt("Next");
            flight.fuelId = row.getString("Fuel");
            flight.fuelAmount = row.getLong("FuelLeft");
            ListTag stops = row.getList("Stops", Tag.TAG_STRING);
            for (int n = 0; n < stops.size(); n++) {
                String stop = stops.getString(n);
                if (!stop.isEmpty()) {
                    flight.stops.add(stop);
                }
            }
            if (!flight.destination.isEmpty()) {
                flights.flights.put(flight.id, flight);
            }
        }
        return flights;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Flight flight : flights.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Rocket", flight.id);
            row.putString("Dimension", flight.dimension);
            row.putInt("X", flight.x);
            row.putInt("Y", flight.y);
            row.putInt("Z", flight.z);
            row.putString("Origin", flight.origin);
            row.putString("Destination", flight.destination);
            row.putString("DestDimension", flight.destDimension);
            row.putInt("DestX", flight.destX);
            row.putInt("DestY", flight.destY);
            row.putInt("DestZ", flight.destZ);
            row.putInt("Next", flight.nextCursor);
            row.putString("Fuel", flight.fuelId);
            row.putLong("FuelLeft", flight.fuelAmount);
            ListTag stops = new ListTag();
            for (String stop : flight.stops) {
                stops.add(StringTag.valueOf(stop));
            }
            row.put("Stops", stops);
            list.add(row);
        }
        tag.put("Flights", list);
        return tag;
    }

    public static final class Flight {
        private UUID id;
        private String dimension = "";
        private int x;
        private int y;
        private int z;
        private String origin = "";
        private String destination = "";
        private String destDimension = "";
        private int destX;
        private int destY;
        private int destZ;
        private final List<String> stops = new ArrayList<>();
        private int nextCursor;
        private String fuelId = "";
        private long fuelAmount;
        private boolean holdTold;
        private boolean riderTold;
        private boolean errorTold;
        private boolean placeTold;
        private int missing;
        private int lastClimb = -1;
        private int lastTicket = -1;

        public UUID id() {
            return id;
        }

        public String dimension() {
            return dimension;
        }

        public int x() {
            return x;
        }

        public int y() {
            return y;
        }

        public int z() {
            return z;
        }

        public String origin() {
            return origin.isEmpty() ? "the pad" : origin;
        }

        public String destination() {
            return destination;
        }

        public String destDimension() {
            return destDimension;
        }

        public int destX() {
            return destX;
        }

        public int destY() {
            return destY;
        }

        public int destZ() {
            return destZ;
        }

        public List<String> stops() {
            return stops;
        }

        public int nextCursor() {
            return nextCursor;
        }

        public String fuelId() {
            return fuelId;
        }

        public long fuelAmount() {
            return fuelAmount;
        }

        public void seen() {
            missing = 0;
        }

        public int bumpMissing() {
            return ++missing;
        }

        public boolean claimHold() {
            if (holdTold) {
                return false;
            }
            holdTold = true;
            return true;
        }

        public boolean claimRider() {
            if (riderTold) {
                return false;
            }
            riderTold = true;
            return true;
        }

        public boolean claimError() {
            if (errorTold) {
                return false;
            }
            errorTold = true;
            return true;
        }

        public boolean claimPlace() {
            if (placeTold) {
                return false;
            }
            placeTold = true;
            return true;
        }

        public boolean claimClimb(int now) {
            if (lastClimb < 0) {
                lastClimb = now;
                return false;
            }
            if (now - lastClimb < 100) {
                return false;
            }
            lastClimb = now;
            return true;
        }

        public boolean claimTicket(int now) {
            if (lastTicket >= 0 && now - lastTicket < 100) {
                return false;
            }
            lastTicket = now;
            return true;
        }
    }
}

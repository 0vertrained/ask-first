package askfirst.people;

import askfirst.types.Region;

/** Somebody made up. Region, kind and language come from our own data, never from the client. */
public record Person(String id, String name, String home, Region region, Kind kind, String language) {}

package com.krikbuzz.match;

import java.util.List;

public final class Lineups {

    private Lineups() {
    }

    public static final List<String> IND_BATTERS = List.of(
            "R. Sharma", "Y. Jaiswal", "V. Kohli", "S. Yadav", "R. Pant",
            "H. Pandya", "R. Jadeja", "A. Patel", "J. Bumrah", "M. Siraj", "A. Singh"
    );

    public static final List<String> AUS_BATTERS = List.of(
            "T. Head", "M. Marsh", "S. Smith", "G. Maxwell", "M. Stoinis",
            "T. David", "M. Wade", "P. Cummins", "M. Starc", "A. Zampa", "J. Hazlewood"
    );

    public static final List<String> AUS_BOWLERS = List.of(
            "M. Starc", "J. Hazlewood", "P. Cummins", "A. Zampa", "G. Maxwell", "M. Stoinis"
    );

    public static final List<String> IND_BOWLERS = List.of(
            "J. Bumrah", "A. Singh", "M. Siraj", "H. Pandya", "R. Jadeja", "A. Patel"
    );

    public static List<String> battersFor(String team) {
        return "AUS".equalsIgnoreCase(team) ? AUS_BATTERS : IND_BATTERS;
    }

    public static List<String> bowlersFor(String bowlingTeam) {
        return "IND".equalsIgnoreCase(bowlingTeam) ? IND_BOWLERS : AUS_BOWLERS;
    }
}

package com.elysium.protocol;

import com.elysium.command.Command;

public class CommandParser extends com.elysium.command.CommandParser {

    public static Command parseCommand(String rawLine) {
        return new CommandParser().parse(rawLine);
    }
}

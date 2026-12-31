// Generated from org/anyconstants/ssh/SshTerminalModeConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.ssh;

public final class SshTerminalModeConstants {
    private SshTerminalModeConstants() {}

    public static final int INDICATES_END_OF_OPTIONS = 0;
    public static final int INTERRUPT_CHARACTER_255_IF_NONE_SIMILARLY_FOR_THE_OTHER_CHARACTERS_NOT_ALL_OF_THESE_CHARACTERS_ARE_SUPPORTED_ON_ALL_SYSTEMS = 1;
    public static final int THE_QUIT_CHARACTER_SENDS_SIGQUIT_SIGNAL_ON_POSIX_SYSTEMS = 2;
    public static final int ERASE_THE_CHARACTER_TO_LEFT_OF_THE_CURSOR = 3;
    public static final int KILL_THE_CURRENT_INPUT_LINE = 4;
    public static final int END_OF_FILE_CHARACTER_SENDS_EOF_FROM_THE_TERMINAL = 5;
    public static final int END_OF_LINE_CHARACTER_IN_ADDITION_TO_CARRIAGE_RETURN_AND_OR_LINEFEED = 6;
    public static final int ADDITIONAL_END_OF_LINE_CHARACTER = 7;
    public static final int CONTINUES_PAUSED_OUTPUT_NORMALLY_CONTROL_Q = 8;
    public static final int PAUSES_OUTPUT_NORMALLY_CONTROL_S = 9;
    public static final int SUSPENDS_THE_CURRENT_PROGRAM = 10;
    public static final int ANOTHER_SUSPEND_CHARACTER = 11;
    public static final int REPRINTS_THE_CURRENT_INPUT_LINE = 12;
    public static final int ERASES_A_WORD_LEFT_OF_CURSOR = 13;
    public static final int ENTER_THE_NEXT_CHARACTER_TYPED_LITERALLY_EVEN_IF_IT_IS_A_SPECIAL_CHARACTER = 14;
    public static final int CHARACTER_TO_FLUSH_OUTPUT = 15;
    public static final int SWITCH_TO_A_DIFFERENT_SHELL_LAYER = 16;
    public static final int PRINTS_SYSTEM_STATUS_LINE_LOAD_COMMAND_PID_ETC = 17;
    public static final int TOGGLES_THE_FLUSHING_OF_TERMINAL_OUTPUT = 18;
    public static final int THE_IGNORE_PARITY_FLAG_THE_PARAMETER_SHOULD_BE_0_IF_THIS_FLAG_IS_FALSE_AND_1_IF_IT_IS_TRUE = 30;
    public static final int MARK_PARITY_AND_FRAMING_ERRORS = 31;
    public static final int ENABLE_CHECKING_OF_PARITY_ERRORS = 32;
    public static final int STRIP_8TH_BIT_OFF_CHARACTERS = 33;
    public static final int MAP_NL_INTO_CR_ON_INPUT = 34;
    public static final int IGNORE_CR_ON_INPUT = 35;
    public static final int MAP_CR_TO_NL_ON_INPUT = 36;
    public static final int TRANSLATE_UPPERCASE_CHARACTERS_TO_LOWERCASE = 37;
    public static final int ENABLE_OUTPUT_FLOW_CONTROL = 38;
    public static final int ANY_CHAR_WILL_RESTART_AFTER_STOP = 39;
    public static final int ENABLE_INPUT_FLOW_CONTROL = 40;
    public static final int RING_BELL_ON_INPUT_QUEUE_FULL = 41;
    public static final int TERMINAL_INPUT_AND_OUTPUT_IS_ASSUMED_TO_BE_ENCODED_IN_UTF_8 = 42;
    public static final int ENABLE_SIGNALS_INTR_QUIT_D_SUSP = 50;
    public static final int CANONICALIZE_INPUT_LINES = 51;
    public static final int ENABLE_INPUT_AND_OUTPUT_OF_UPPERCASE_CHARACTERS_BY_PRECEDING_THEIR_LOWERCASE_EQUIVALENTS_WITH = 52;
    public static final int ENABLE_ECHOING = 53;
    public static final int VISUALLY_ERASE_CHARS = 54;
    public static final int KILL_CHARACTER_DISCARDS_CURRENT_LINE = 55;
    public static final int ECHO_NL_EVEN_IF_ECHO_IS_OFF = 56;
    public static final int DON_T_FLUSH_AFTER_INTERRUPT = 57;
    public static final int STOP_BACKGROUND_JOBS_FROM_OUTPUT = 58;
    public static final int ENABLE_EXTENSIONS = 59;
    public static final int ECHO_CONTROL_CHARACTERS_AS_CHAR = 60;
    public static final int VISUAL_ERASE_FOR_LINE_KILL = 61;
    public static final int RETYPE_PENDING_INPUT = 62;
    public static final int ENABLE_OUTPUT_PROCESSING = 70;
    public static final int CONVERT_LOWERCASE_TO_UPPERCASE = 71;
    public static final int MAP_NL_TO_CR_NL = 72;
    public static final int TRANSLATE_CARRIAGE_RETURN_TO_NEWLINE_OUTPUT = 73;
    public static final int TRANSLATE_NEWLINE_TO_CARRIAGE_RETURN_NEWLINE_OUTPUT = 74;
    public static final int NEWLINE_PERFORMS_A_CARRIAGE_RETURN_OUTPUT = 75;
    public static final int VALUE_7_BIT_MODE = 90;
    public static final int VALUE_8_BIT_MODE = 91;
    public static final int PARITY_ENABLE = 92;
    public static final int ODD_PARITY_ELSE_EVEN = 93;
    public static final int SPECIFIES_THE_INPUT_BAUD_RATE_IN_BITS_PER_SECOND = 128;
    public static final int SPECIFIES_THE_OUTPUT_BAUD_RATE_IN_BITS_PER_SECOND = 129;
}

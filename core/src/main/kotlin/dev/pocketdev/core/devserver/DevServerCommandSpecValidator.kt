package dev.pocketdev.core.devserver

object DevServerCommandSpecValidator {

    const val MAX_ARGUMENTS = 64
    const val MAX_ARGUMENT_LENGTH = 4_096
    const val MAX_ENVIRONMENT_ENTRIES = 16
    const val MAX_ENVIRONMENT_LENGTH = 4_096

    private val FORBIDDEN_PROGRAMS = setOf(
        "sh", "bash", "zsh", "fish", "cmd", "cmd.exe", "powershell", "powershell.exe",
    )
    private val ALLOWED_ENVIRONMENT_KEYS = setOf(
        "HOME", "PATH", "LANG", "LC_ALL", "NODE_ENV", "PORT", "HOST",
    )
    private val CONTROL_CHARACTER = Regex("[\\u0000-\\u001F\\u007F]")

    fun validate(spec: DevServerCommandSpec): DevServerValidationResult {
        val program = spec.programPath.trim()
        if (program.isEmpty()) return invalid(DevServerValidationResult.Reason.BLANK_PROGRAM)
        if (CONTROL_CHARACTER.containsMatchIn(program)) {
            return invalid(DevServerValidationResult.Reason.CONTROL_CHARACTER, "program path")
        }
        if (program.substringAfterLast('/').lowercase() in FORBIDDEN_PROGRAMS) {
            return invalid(DevServerValidationResult.Reason.FORBIDDEN_PROGRAM, program)
        }
        if (spec.args.size > MAX_ARGUMENTS) {
            return invalid(DevServerValidationResult.Reason.TOO_MANY_ARGUMENTS, "${spec.args.size}")
        }
        for (arg in spec.args) {
            if (CONTROL_CHARACTER.containsMatchIn(arg)) {
                return invalid(DevServerValidationResult.Reason.CONTROL_CHARACTER, "argument")
            }
            if (arg.length > MAX_ARGUMENT_LENGTH) {
                return invalid(DevServerValidationResult.Reason.ARGUMENT_TOO_LONG)
            }
        }
        if (spec.environment.size > MAX_ENVIRONMENT_ENTRIES) {
            return invalid(DevServerValidationResult.Reason.UNSUPPORTED_ENVIRONMENT, "too many entries")
        }
        for ((key, value) in spec.environment) {
            if (key !in ALLOWED_ENVIRONMENT_KEYS) {
                return invalid(DevServerValidationResult.Reason.UNSUPPORTED_ENVIRONMENT, key)
            }
            if (value.length > MAX_ENVIRONMENT_LENGTH || CONTROL_CHARACTER.containsMatchIn(value)) {
                return invalid(DevServerValidationResult.Reason.ENVIRONMENT_TOO_LONG, key)
            }
        }
        return DevServerValidationResult.Valid
    }

    private fun invalid(
        reason: DevServerValidationResult.Reason,
        detail: String = "",
    ): DevServerValidationResult.Invalid = DevServerValidationResult.Invalid(reason, detail)
}

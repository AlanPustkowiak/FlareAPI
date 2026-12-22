package com.stowa.FlareAPI.role;

public enum Permission {
    EMPLOYEES_READ_ALL(
            "HR",
            "Podgląd wszystkich pracowników",
            "Dostęp do pełnej listy i danych wszystkich pracowników"),
    EMPLOYEES_WRITE("HR", "Zarządzanie pracownikami", "Dodawanie, edycja i usuwanie pracowników"),
    DEPARTMENTS_WRITE(
            "HR", "Zarządzanie departamentami", "Dodawanie, edycja i usuwanie departamentów"),
    ACCOUNTS_MANAGE(
            "Administracja",
            "Zarządzanie kontami",
            "Zakładanie kont, przypisywanie ról oraz aktywacja i dezaktywacja"),
    PASSWORDS_RESET(
            "Administracja",
            "Resetowanie haseł",
            "Ustawianie tymczasowego hasła dla innego użytkownika"),
    ROLES_MANAGE(
            "Administracja",
            "Zarządzanie rolami",
            "Tworzenie, edycja i usuwanie ról oraz ich uprawnień");

    private final String group;
    private final String label;
    private final String description;

    Permission(String group, String label, String description) {
        this.group = group;
        this.label = label;
        this.description = description;
    }

    public String group() {
        return group;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}

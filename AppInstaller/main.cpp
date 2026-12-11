#define _WIN32_WINNT 0x0601
#define NTDDI_VERSION 0x06010000

#include <windows.h>
#include <winhttp.h>
#include <commctrl.h>
#include <urlmon.h>
#include <shlobj.h>
#include <uxtheme.h>
#include <dwmapi.h>
#include <string>
#include <vector>
#include <algorithm>
#include <sstream>
#include <map>

#pragma comment(lib, "comctl32.lib")
#pragma comment(lib, "urlmon.lib")
#pragma comment(lib, "shell32.lib")
#pragma comment(lib, "uxtheme.lib")
#pragma comment(lib, "dwmapi.lib")
#pragma comment(lib, "winhttp.lib")
#pragma comment(lib, "msimg32.lib")
#pragma comment(linker,"\"/manifestdependency:type='win32' name='Microsoft.Windows.Common-Controls' version='6.0.0.0' processorArchitecture='*' publicKeyToken='6595b64144ccf1df' language='*'\"")
#pragma comment(linker, "/SUBSYSTEM:WINDOWS /ENTRY:wWinMainCRTStartup")

#define ID_TAB_DL 101
#define ID_TAB_PC 102
#define ID_COMBO_VERSION 103
#define ID_RADIO_SERVER 104
#define ID_RADIO_CLIENT 105
#define ID_EDIT_PATH 106
#define ID_BTN_BROWSE 107
#define ID_BTN_INSTALL 108
#define ID_BTN_LANG 109
#define ID_BTN_BROWSE_FILE 110
#define ID_EDIT_FILE 111
#define ID_BTN_THEME 112
#define ID_TIMER_NOTIFY 113
#define ID_CHECK_STABLE 114
#define ID_TIMER_FETCH_TIMEOUT 115
#define ID_EDIT_CONSOLE 117
#define ID_CHECK_AUTO_DETECT 118

#define ID_LANG_EN 201
#define ID_LANG_RU 202
#define ID_LANG_DE 203
#define ID_LANG_ES 204
#define ID_LANG_FR 205
#define ID_LANG_PL 206
#define ID_LANG_UA 207
#define ID_LANG_CN 208

#define WM_APP_INSTALL_DONE (WM_APP + 1)
#define WM_APP_RELEASES_LOADED (WM_APP + 2)
#define WM_APP_FETCH_ERROR (WM_APP + 3)
#define WM_APP_LOG (WM_APP + 4)

struct VersionInfo {
    std::wstring name;
    std::wstring url;
    bool isClient;
    bool isStable;
};

struct InstallParams {
    HWND hwnd = NULL;
    bool isDownload = false;
    std::wstring url;
    std::wstring targetPath;
    std::wstring localFile;
};

std::vector<VersionInfo> g_AllVersions;
std::wstring g_CurrentLang = L"EN";
int g_Theme = 3;
HBRUSH g_hBgBrush = NULL;
HBRUSH g_hEditBgBrush = NULL;
COLORREF g_BgColor = RGB(240, 240, 240);
COLORREF g_TextColor = RGB(0, 0, 0);
COLORREF g_EditBgColor = RGB(255, 255, 255);
COLORREF g_EditTextColor = RGB(0, 0, 0);
bool g_ShowOnlyStable = false;
bool g_HasStableVersions = false;
int g_CurTab = 0;
bool g_IsInstalling = false;
bool g_AutoDetectEnabled = false;

wchar_t g_TabDlBuf[256] = L"Download";
wchar_t g_TabPcBuf[256] = L"Local Installation";

HWND hBtnTabDl = NULL, hBtnTabPc = NULL;
HWND hCombo = NULL, hRadioServer = NULL, hRadioClient = NULL;
HWND hEditPath = NULL, hBtnBrowse = NULL, hBtnInstall = NULL, hBtnLang = NULL;
HWND hBtnBrowseFile = NULL, hEditFile = NULL, hBtnTheme = NULL;
HWND hLblVer = NULL, hLblFile = NULL, hLblLoc = NULL, hLblPath = NULL;
HWND hCheckStable = NULL, hCheckAutoDetect = NULL;
HWND hNotifyWnd = NULL;
HWND hEditConsole = NULL;
std::wstring g_NotifyText;
bool g_NotifySuccess = true;

HINTERNET g_hSession = NULL;
HINTERNET g_hConnect = NULL;
HINTERNET g_hRequest = NULL;
volatile bool g_bFetchCancelled = false;

std::wstring Utf8ToUtf16(const std::string& str) {
    if (str.empty()) return std::wstring();
    int size_needed = MultiByteToWideChar(CP_UTF8, 0, &str[0], (int)str.size(), NULL, 0);
    std::wstring wstrTo(size_needed, 0);
    MultiByteToWideChar(CP_UTF8, 0, &str[0], (int)str.size(), &wstrTo[0], size_needed);
    return wstrTo;
}

std::string ExtractJsonString(const std::string& json, const std::string& key, size_t startPos, size_t* pEnd) {
    std::string searchKey = "\"" + key + "\":";
    size_t pos = json.find(searchKey, startPos);
    if (pos == std::string::npos) { if (pEnd) *pEnd = startPos; return ""; }
    pos += searchKey.length();
    while (pos < json.length() && (json[pos] == ' ' || json[pos] == '\t' || json[pos] == '\n' || json[pos] == '\r')) pos++;
    if (pos >= json.length() || json[pos] != '"') { if (pEnd) *pEnd = startPos; return ""; }
    pos++;
    size_t endPos = pos;
    while (endPos < json.length()) {
        if (json[endPos] == '\\') {
            endPos += 2;
            continue;
        }
        if (json[endPos] == '"') break;
        endPos++;
    }
    if (endPos >= json.length()) { if (pEnd) *pEnd = startPos; return ""; }
    if (pEnd) *pEnd = endPos + 1;
    return json.substr(pos, endPos - pos);
}

void LogMessage(HWND hwnd, const std::wstring& msg) {
    std::wstring* pMsg = new std::wstring(msg);
    PostMessageW(hwnd, WM_APP_LOG, 0, (LPARAM)pMsg);
}

DWORD WINAPI FetchReleasesThread(LPVOID lpParam) {
    HWND hwnd = (HWND)lpParam;
    g_bFetchCancelled = false;

    g_hSession = WinHttpOpen(L"ItemStacksInstaller/1.0",
        WINHTTP_ACCESS_TYPE_AUTOMATIC_PROXY,
        WINHTTP_NO_PROXY_NAME, WINHTTP_NO_PROXY_BYPASS, 0);
    if (!g_hSession) {
        PostMessageW(hwnd, WM_APP_FETCH_ERROR, 0, 0);
        return 0;
    }

    WinHttpSetTimeouts(g_hSession, 8000, 8000, 8000, 8000);

    g_hConnect = WinHttpConnect(g_hSession, L"api.github.com", INTERNET_DEFAULT_HTTPS_PORT, 0);
    if (!g_hConnect) {
        if (!g_bFetchCancelled) PostMessageW(hwnd, WM_APP_FETCH_ERROR, 0, 0);
        WinHttpCloseHandle(g_hSession);
        g_hSession = NULL;
        return 0;
    }

    g_hRequest = WinHttpOpenRequest(g_hConnect, L"GET",
        L"/repos/Alreiw/ItemStacks/releases", NULL,
        WINHTTP_NO_REFERER, WINHTTP_DEFAULT_ACCEPT_TYPES,
        WINHTTP_FLAG_SECURE);
    if (!g_hRequest) {
        if (!g_bFetchCancelled) PostMessageW(hwnd, WM_APP_FETCH_ERROR, 0, 0);
        WinHttpCloseHandle(g_hConnect);
        WinHttpCloseHandle(g_hSession);
        return 0;
    }

    const wchar_t* headers =
        L"User-Agent: ItemStacksInstaller/1.0\r\n"
        L"Accept: application/vnd.github+json\r\n"
        L"X-GitHub-Api-Version: 2022-11-28\r\n";

    BOOL bResults = WinHttpSendRequest(g_hRequest, headers, (DWORD)-1,
        WINHTTP_NO_REQUEST_DATA, 0, 0, 0);

    if (bResults) bResults = WinHttpReceiveResponse(g_hRequest, NULL);

    DWORD statusCode = 0;
    DWORD statusCodeSize = sizeof(statusCode);
    if (bResults) {
        WinHttpQueryHeaders(g_hRequest,
            WINHTTP_QUERY_STATUS_CODE | WINHTTP_QUERY_FLAG_NUMBER,
            WINHTTP_HEADER_NAME_BY_INDEX, &statusCode, &statusCodeSize,
            WINHTTP_NO_HEADER_INDEX);
    }

    std::string responseData;
    if (bResults && statusCode == 200) {
        DWORD bytesAvailable = 0;
        while (!g_bFetchCancelled && WinHttpQueryDataAvailable(g_hRequest, &bytesAvailable) && bytesAvailable > 0) {
            std::string chunk(bytesAvailable, '\0');
            DWORD bytesRead = 0;
            if (WinHttpReadData(g_hRequest, &chunk[0], bytesAvailable, &bytesRead)) {
                responseData.append(chunk.data(), bytesRead);
            }
            else break;
        }
    }

    if (g_hRequest) { WinHttpCloseHandle(g_hRequest); g_hRequest = NULL; }
    if (g_hConnect) { WinHttpCloseHandle(g_hConnect); g_hConnect = NULL; }
    if (g_hSession) { WinHttpCloseHandle(g_hSession); g_hSession = NULL; }

    if (g_bFetchCancelled) return 0;

    if (statusCode != 200 || responseData.empty()) {
        PostMessageW(hwnd, WM_APP_FETCH_ERROR, 0, 0);
        return 0;
    }

    std::vector<VersionInfo> newVersions;
    size_t releasePos = 0;
    while ((releasePos = responseData.find("\"tag_name\":", releasePos)) != std::string::npos) {
        size_t nextReleasePos = responseData.find("\"tag_name\":", releasePos + 10);
        if (nextReleasePos == std::string::npos) nextReleasePos = responseData.length();

        std::string releaseChunk = responseData.substr(releasePos, nextReleasePos - releasePos);

        std::string lowerChunk = releaseChunk;
        std::transform(lowerChunk.begin(), lowerChunk.end(), lowerChunk.begin(), ::tolower);

        bool isStable = (lowerChunk.find("oq-stable") != std::string::npos);

        size_t assetsPos = releaseChunk.find("\"assets\":[");
        if (assetsPos != std::string::npos) {
            size_t assetsEnd = releaseChunk.find("]", assetsPos);
            if (assetsEnd != std::string::npos) {
                size_t assetPos = assetsPos;
                while ((assetPos = releaseChunk.find("\"browser_download_url\":", assetPos)) != std::string::npos && assetPos < assetsEnd) {
                    size_t nameEnd = 0;
                    std::string assetName = ExtractJsonString(releaseChunk, "name", assetPos, &nameEnd);
                    if (assetName.empty() || assetName.length() < 4 || assetName.substr(assetName.length() - 4) != ".jar") {
                        assetPos += 20;
                        continue;
                    }

                    size_t urlEnd = 0;
                    std::string downloadUrl = ExtractJsonString(releaseChunk, "browser_download_url", assetPos, &urlEnd);
                    if (downloadUrl.empty()) { assetPos += 20; continue; }

                    bool isClient = false;
                    std::string lowerName = assetName;
                    std::transform(lowerName.begin(), lowerName.end(), lowerName.begin(), ::tolower);
                    if (lowerName.find("fabric") != std::string::npos) {
                        isClient = true;
                    }

                    newVersions.push_back({
                        Utf8ToUtf16(assetName),
                        Utf8ToUtf16(downloadUrl),
                        isClient,
                        isStable
                        });

                    assetPos = nameEnd > assetPos ? nameEnd : assetPos + 20;
                }
            }
        }
        releasePos = nextReleasePos;
    }

    g_AllVersions = newVersions;
    PostMessageW(hwnd, WM_APP_RELEASES_LOADED, g_AllVersions.empty() ? 0 : 1, 0);
    return 0;
}

void SaveSettings() {
    HKEY hKey;
    if (RegCreateKeyExW(HKEY_CURRENT_USER, L"Software\\ItemStacksInstaller", 0, NULL, 0, KEY_WRITE, NULL, &hKey, NULL) == ERROR_SUCCESS) {
        RegSetValueExW(hKey, L"Language", 0, REG_SZ, (const BYTE*)g_CurrentLang.c_str(), (DWORD)((g_CurrentLang.length() + 1) * sizeof(wchar_t)));
        RegSetValueExW(hKey, L"Theme", 0, REG_DWORD, (const BYTE*)&g_Theme, sizeof(g_Theme));
        DWORD dwAuto = g_AutoDetectEnabled ? 1 : 0;
        RegSetValueExW(hKey, L"AutoDetect", 0, REG_DWORD, (const BYTE*)&dwAuto, sizeof(dwAuto));

        if (hEditPath) {
            wchar_t path[MAX_PATH];
            GetWindowTextW(hEditPath, path, MAX_PATH);
            RegSetValueExW(hKey, L"InstallPath", 0, REG_SZ, (const BYTE*)path, (DWORD)((wcslen(path) + 1) * sizeof(wchar_t)));
        }
        RegCloseKey(hKey);
    }
}

void LoadSettings() {
    HKEY hKey;
    wchar_t buf[256] = L"EN";
    DWORD size = sizeof(buf);
    DWORD dwTheme = 3, dwAuto = 0;
    DWORD dwSize = sizeof(dwTheme), dwAutoSize = sizeof(dwAuto);

    if (RegOpenKeyExW(HKEY_CURRENT_USER, L"Software\\ItemStacksInstaller", 0, KEY_READ, &hKey) == ERROR_SUCCESS) {
        if (RegQueryValueExW(hKey, L"Language", NULL, NULL, (LPBYTE)buf, &size) == ERROR_SUCCESS) {
            g_CurrentLang = buf;
        }
        else {
            g_CurrentLang = L"EN";
        }

        if (RegQueryValueExW(hKey, L"Theme", NULL, NULL, (LPBYTE)&dwTheme, &dwSize) == ERROR_SUCCESS) {
            g_Theme = dwTheme;
        }

        if (RegQueryValueExW(hKey, L"AutoDetect", NULL, NULL, (LPBYTE)&dwAuto, &dwAutoSize) == ERROR_SUCCESS) {
            g_AutoDetectEnabled = (dwAuto == 1);
        }

        wchar_t path[MAX_PATH] = { 0 };
        DWORD pathSize = sizeof(path);
        if (RegQueryValueExW(hKey, L"InstallPath", NULL, NULL, (LPBYTE)path, &pathSize) == ERROR_SUCCESS) {
            SetWindowTextW(hEditPath, path);
        }
        else {
            wchar_t appdata[MAX_PATH];
            if (GetEnvironmentVariableW(L"APPDATA", appdata, MAX_PATH)) {
                std::wstring defPath = std::wstring(appdata) + L"\\.minecraft\\mods";
                SetWindowTextW(hEditPath, defPath.c_str());
            }
        }
        RegCloseKey(hKey);
    }
    else {
        wchar_t appdata[MAX_PATH];
        if (GetEnvironmentVariableW(L"APPDATA", appdata, MAX_PATH)) {
            std::wstring defPath = std::wstring(appdata) + L"\\.minecraft\\mods";
            SetWindowTextW(hEditPath, defPath.c_str());
        }
    }
}

std::wstring GetText(const std::wstring& key) {
    static std::map<std::wstring, std::map<std::wstring, std::wstring>> translations = {
        {L"RU", {
            {L"title", L"Установщик ItemStacks"}, {L"tab_dl", L"Скачать"}, {L"tab_pc", L"Локальная установка"},
            {L"ver_lbl", L"Выберите версию:"}, {L"loc_lbl", L"Куда установить:"}, {L"loc_srv", L"Сервер"},
            {L"loc_cli", L"Клиент"}, {L"path_lbl_srv", L"Папка сервера:"}, {L"path_lbl_cli", L"Папка клиента:"},
            {L"file_lbl", L"Выберите файл .jar:"}, {L"install", L"УСТАНОВИТЬ"}, {L"downloading", L"Загрузка..."},
            {L"success", L"Успешно установлено"}, {L"error", L"Ошибка"}, {L"err_path", L"Сначала выберите папку"},
            {L"err_file", L"Сначала выберите .jar файл"}, {L"stable_only", L"Только стабильные версии"},
            {L"to_folder", L"в папку"}, {L"loading", L"Загрузка списка..."}, {L"load_error", L"Не удалось загрузить список"},
            {L"timeout", L"Превышено время ожидания"}, {L"no_releases", L"Версии не найдены"},
            {L"auto_detect", L"Автоопределение"}, {L"auto_detect_ok", L"Сервер найден и выбран"},
            {L"auto_detect_fail", L"Сервер не найден в папке"}, {L"warn_paper_fabric", L"ВНИМАНИЕ: Вы скачали плагин Paper на сервер Fabric"},
            {L"console_init", L"Консоль инициализирована."}
        }},
        {L"EN", {
            {L"title", L"ItemStacks Installer"}, {L"tab_dl", L"Download"}, {L"tab_pc", L"Local Installation"},
            {L"ver_lbl", L"Select version:"}, {L"loc_lbl", L"Install Target:"}, {L"loc_srv", L"Server"},
            {L"loc_cli", L"Client"}, {L"path_lbl_srv", L"Server Folder:"}, {L"path_lbl_cli", L"Client Folder:"},
            {L"file_lbl", L"Select .jar file:"}, {L"install", L"INSTALL"}, {L"downloading", L"Downloading..."},
            {L"success", L"Successfully installed"}, {L"error", L"Error"}, {L"err_path", L"Select a folder"},
            {L"err_file", L"Select a file"}, {L"stable_only", L"Stable versions only"}, {L"to_folder", L"to"},
            {L"loading", L"Loading list..."}, {L"load_error", L"Failed to load"}, {L"timeout", L"Request timed out"},
            {L"no_releases", L"No versions found"}, {L"auto_detect", L"Auto Detect"},
            {L"auto_detect_ok", L"Server detected and selected"}, {L"auto_detect_fail", L"Server not found in folder"},
            {L"warn_paper_fabric", L"WARNING: You downloaded a Paper plugin for a Fabric server"},
            {L"console_init", L"Console initialized."}
        }},
        {L"DE", {
            {L"title", L"ItemStacks Installer"}, {L"tab_dl", L"Herunterladen"}, {L"tab_pc", L"Lokale Installation"},
            {L"ver_lbl", L"Version wählen:"}, {L"loc_lbl", L"Installationsziel:"}, {L"loc_srv", L"Server"},
            {L"loc_cli", L"Client"}, {L"path_lbl_srv", L"Server-Ordner:"}, {L"path_lbl_cli", L"Client-Ordner:"},
            {L"file_lbl", L".jar-Datei wählen:"}, {L"install", L"INSTALLIEREN"}, {L"downloading", L"Herunterladen..."},
            {L"success", L"Erfolgreich installiert"}, {L"error", L"Fehler"}, {L"err_path", L"Ordner wählen"},
            {L"err_file", L"Datei wählen"}, {L"stable_only", L"Nur stabile Versionen"}, {L"to_folder", L"nach"},
            {L"loading", L"Liste wird geladen..."}, {L"load_error", L"Fehler beim Laden"}, {L"timeout", L"Zeitüberschreitung"},
            {L"no_releases", L"Keine Versionen gefunden"}, {L"auto_detect", L"Autoerkennung"},
            {L"auto_detect_ok", L"Server erkannt und ausgewählt"}, {L"auto_detect_fail", L"Server nicht im Ordner gefunden"},
            {L"warn_paper_fabric", L"WARNUNG: Sie haben ein Paper-Plugin für einen Fabric-Server heruntergeladen"},
            {L"console_init", L"Konsole initialisiert."}
        }},
        {L"ES", {
            {L"title", L"Instalador de ItemStacks"}, {L"tab_dl", L"Descargar"}, {L"tab_pc", L"Instalación local"},
            {L"ver_lbl", L"Seleccionar versión:"}, {L"loc_lbl", L"Destino:"}, {L"loc_srv", L"Servidor"},
            {L"loc_cli", L"Cliente"}, {L"path_lbl_srv", L"Carpeta del servidor:"}, {L"path_lbl_cli", L"Carpeta del cliente:"},
            {L"file_lbl", L"Seleccionar .jar:"}, {L"install", L"INSTALAR"}, {L"downloading", L"Descargando..."},
            {L"success", L"Instalado con éxito"}, {L"error", L"Error"}, {L"err_path", L"Selecciona una carpeta"},
            {L"err_file", L"Selecciona un archivo"}, {L"stable_only", L"Solo versiones estables"}, {L"to_folder", L"en"},
            {L"loading", L"Cargando lista..."}, {L"load_error", L"Error al cargar"}, {L"timeout", L"Tiempo de espera agotado"},
            {L"no_releases", L"No se encontraron versiones"}, {L"auto_detect", L"Detección automática"},
            {L"auto_detect_ok", L"Servidor detectado y seleccionado"}, {L"auto_detect_fail", L"Servidor no encontrado en la carpeta"},
            {L"warn_paper_fabric", L"ADVERTENCIA: Has descargado un plugin de Paper para un servidor de Fabric"},
            {L"console_init", L"Consola inicializada."}
        }},
        {L"FR", {
            {L"title", L"Installateur ItemStacks"}, {L"tab_dl", L"Télécharger"}, {L"tab_pc", L"Installation locale"},
            {L"ver_lbl", L"Choisir la version:"}, {L"loc_lbl", L"Destination:"}, {L"loc_srv", L"Serveur"},
            {L"loc_cli", L"Client"}, {L"path_lbl_srv", L"Dossier serveur:"}, {L"path_lbl_cli", L"Dossier client:"},
            {L"file_lbl", L"Choisir un .jar:"}, {L"install", L"INSTALLER"}, {L"downloading", L"Téléchargement..."},
            {L"success", L"Installé avec succès"}, {L"error", L"Erreur"}, {L"err_path", L"Choisissez un dossier"},
            {L"err_file", L"Choisissez un fichier"}, {L"stable_only", L"Versions stables uniquement"}, {L"to_folder", L"dans"},
            {L"loading", L"Chargement..."}, {L"load_error", L"Erreur de chargement"}, {L"timeout", L"Délai dépassé"},
            {L"no_releases", L"Aucune version trouvée"}, {L"auto_detect", L"Détection automatique"},
            {L"auto_detect_ok", L"Serveur détecté et sélectionné"}, {L"auto_detect_fail", L"Serveur non trouvé dans le dossier"},
            {L"warn_paper_fabric", L"AVERTISSEMENT: Vous avez téléchargé un plugin Paper pour un serveur Fabric"},
            {L"console_init", L"Console initialisée."}
        }},
        {L"PL", {
            {L"title", L"Instalator ItemStacks"}, {L"tab_dl", L"Pobierz"}, {L"tab_pc", L"Instalacja lokalna"},
            {L"ver_lbl", L"Wybierz wersję:"}, {L"loc_lbl", L"Cel instalacji:"}, {L"loc_srv", L"Serwer"},
            {L"loc_cli", L"Klient"}, {L"path_lbl_srv", L"Folder serwera:"}, {L"path_lbl_cli", L"Folder klienta:"},
            {L"file_lbl", L"Wybierz plik .jar:"}, {L"install", L"ZAINSTALUJ"}, {L"downloading", L"Pobieranie..."},
            {L"success", L"Pomyślnie zainstalowano"}, {L"error", L"Błąd"}, {L"err_path", L"Wybierz folder"},
            {L"err_file", L"Wybierz plik"}, {L"stable_only", L"Tylko stabilne wersje"}, {L"to_folder", L"do"},
            {L"loading", L"Ładowanie listy..."}, {L"load_error", L"Błąd ładowania"}, {L"timeout", L"Przekroczono limit czasu"},
            {L"no_releases", L"Nie znaleziono wersji"}, {L"auto_detect", L"Automatyczne wykrywanie"},
            {L"auto_detect_ok", L"Serwer wykryty i wybrany"}, {L"auto_detect_fail", L"Nie znaleziono serwera w folderze"},
            {L"warn_paper_fabric", L"OSTRZEŻENIE: Pobrałeś plugin Paper dla serwera Fabric"},
            {L"console_init", L"Konsola zainicjalizowana."}
        }},
        {L"UA", {
            {L"title", L"Інсталятор ItemStacks"}, {L"tab_dl", L"Завантажити"}, {L"tab_pc", L"Локальне встановлення"},
            {L"ver_lbl", L"Оберіть версію:"}, {L"loc_lbl", L"Куди встановити:"}, {L"loc_srv", L"Сервер"},
            {L"loc_cli", L"Клієнт"}, {L"path_lbl_srv", L"Тека сервера:"}, {L"path_lbl_cli", L"Тека клієнта:"},
            {L"file_lbl", L"Оберіть файл .jar:"}, {L"install", L"ВСТАНОВИТИ"}, {L"downloading", L"Завантаження..."},
            {L"success", L"Успішно встановлено"}, {L"error", L"Помилка"}, {L"err_path", L"Оберіть теку"},
            {L"err_file", L"Оберіть файл"}, {L"stable_only", L"Тільки стабільні версії"}, {L"to_folder", L"в"},
            {L"loading", L"Завантаження списку..."}, {L"load_error", L"Помилка завантаження"}, {L"timeout", L"Перевищено час очікування"},
            {L"no_releases", L"Версій не знайдено"}, {L"auto_detect", L"Автовизначення"},
            {L"auto_detect_ok", L"Сервер знайдено та обрано"}, {L"auto_detect_fail", L"Сервер не знайдено в теці"},
            {L"warn_paper_fabric", L"УВАГА: Ви завантажили плагін Paper для сервера Fabric"},
            {L"console_init", L"Консоль ініціалізована."}
        }},
        {L"CN", {
            {L"title", L"ItemStacks 安装器"}, {L"tab_dl", L"下载"}, {L"tab_pc", L"本地安装"},
            {L"ver_lbl", L"选择版本:"}, {L"loc_lbl", L"安装目标:"}, {L"loc_srv", L"服务端"},
            {L"loc_cli", L"客户端"}, {L"path_lbl_srv", L"服务端文件夹:"}, {L"path_lbl_cli", L"客户端文件夹:"},
            {L"file_lbl", L"选择 .jar 文件:"}, {L"install", L"安装"}, {L"downloading", L"下载中..."},
            {L"success", L"安装成功"}, {L"error", L"错误"}, {L"err_path", L"请选择文件夹"},
            {L"err_file", L"请选择文件"}, {L"stable_only", L"仅稳定版本"}, {L"to_folder", L"到"},
            {L"loading", L"正在加载列表..."}, {L"load_error", L"加载失败"}, {L"timeout", L"超时"},
            {L"no_releases", L"未找到版本"}, {L"auto_detect", L"自动检测"},
            {L"auto_detect_ok", L"服务器已检测并选择"}, {L"auto_detect_fail", L"文件夹中未找到服务器"},
            {L"warn_paper_fabric", L"警告: 您为 Fabric 服务器下载了 Paper 插件"},
            {L"console_init", L"控制台已初始化。"}
        }}
    };

    if (translations.count(g_CurrentLang) && translations[g_CurrentLang].count(key)) {
        return translations[g_CurrentLang][key];
    }
    return L"";
}

bool IsSystemDark() {
    HKEY hKey;
    DWORD value = 1;
    DWORD size = sizeof(value);
    if (RegOpenKeyExW(HKEY_CURRENT_USER, L"Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", 0, KEY_READ, &hKey) == ERROR_SUCCESS) {
        RegQueryValueExW(hKey, L"AppsUseLightTheme", NULL, NULL, (LPBYTE)&value, &size);
        RegCloseKey(hKey);
    }
    return value == 0;
}

void ApplyTheme(HWND hwnd) {
    bool isDark = (g_Theme == 2) || (g_Theme == 0 && IsSystemDark());

    if (g_Theme == 3) {
        g_BgColor = RGB(245, 240, 255);
        g_TextColor = RGB(40, 40, 40);
        g_EditBgColor = RGB(255, 255, 255);
        g_EditTextColor = RGB(0, 0, 0);
    }
    else if (isDark) {
        g_BgColor = RGB(30, 30, 30);
        g_TextColor = RGB(240, 240, 240);
        g_EditBgColor = RGB(45, 45, 45);
        g_EditTextColor = RGB(240, 240, 240);
        BOOL b = TRUE;
        DwmSetWindowAttribute(hwnd, 20, &b, sizeof(b));
    }
    else {
        g_BgColor = RGB(240, 240, 240);
        g_TextColor = RGB(0, 0, 0);
        g_EditBgColor = RGB(255, 255, 255);
        g_EditTextColor = RGB(0, 0, 0);
        BOOL b = FALSE;
        DwmSetWindowAttribute(hwnd, 20, &b, sizeof(b));
    }

    if (hCombo) SetWindowTheme(hCombo, isDark ? L"DarkMode_CFD" : L"", isDark ? NULL : L"");
    if (hRadioServer) SetWindowTheme(hRadioServer, L"", L"");
    if (hRadioClient) SetWindowTheme(hRadioClient, L"", L"");
    if (hCheckStable) SetWindowTheme(hCheckStable, L"", L"");
    if (hCheckAutoDetect) SetWindowTheme(hCheckAutoDetect, L"", L"");
    if (hEditConsole) SetWindowTheme(hEditConsole, L"", L"");

    if (g_hBgBrush) DeleteObject(g_hBgBrush);
    g_hBgBrush = CreateSolidBrush(g_BgColor);
    if (g_hEditBgBrush) DeleteObject(g_hEditBgBrush);
    g_hEditBgBrush = CreateSolidBrush(g_EditBgColor);

    SetClassLongPtr(hwnd, GCLP_HBRBACKGROUND, (LONG_PTR)g_hBgBrush);
    RedrawWindow(hwnd, NULL, NULL, RDW_INVALIDATE | RDW_ERASE | RDW_ALLCHILDREN | RDW_UPDATENOW);
    SaveSettings();
}

void ForceLabelUpdate(HWND hwnd, HWND hLabel, const std::wstring& text) {
    RECT rc;
    GetWindowRect(hLabel, &rc);
    MapWindowPoints(NULL, hwnd, (LPPOINT)&rc, 2);
    InvalidateRect(hwnd, &rc, TRUE);
    SetWindowTextW(hLabel, text.c_str());
    UpdateWindow(hwnd);
}

void SetDefaultPath(HWND hwnd) {
    bool isClient = (IsDlgButtonChecked(hwnd, ID_RADIO_CLIENT) == BST_CHECKED);
    if (isClient) {
        wchar_t appdata[MAX_PATH];
        if (GetEnvironmentVariableW(L"APPDATA", appdata, MAX_PATH)) {
            std::wstring path = std::wstring(appdata) + L"\\.minecraft\\mods";
            SetWindowTextW(hEditPath, path.c_str());
        }
    }
    else {
        SetWindowTextW(hEditPath, L"");
    }
    SaveSettings();
}

void UpdateUILanguage(HWND hwnd) {
    SetWindowTextW(hwnd, GetText(L"title").c_str());
    wcscpy_s(g_TabDlBuf, GetText(L"tab_dl").c_str());
    wcscpy_s(g_TabPcBuf, GetText(L"tab_pc").c_str());
    SetWindowTextW(hBtnTabDl, g_TabDlBuf);
    SetWindowTextW(hBtnTabPc, g_TabPcBuf);
    SetWindowTextW(hBtnInstall, GetText(L"install").c_str());
    std::wstring btn_lang = L"🌐 " + g_CurrentLang;
    SetWindowTextW(hBtnLang, btn_lang.c_str());
    SetWindowTextW(hRadioServer, GetText(L"loc_srv").c_str());
    SetWindowTextW(hRadioClient, GetText(L"loc_cli").c_str());
    SetWindowTextW(hLblVer, GetText(L"ver_lbl").c_str());
    SetWindowTextW(hLblFile, GetText(L"file_lbl").c_str());
    SetWindowTextW(hLblLoc, GetText(L"loc_lbl").c_str());
    SetWindowTextW(hCheckStable, GetText(L"stable_only").c_str());
    SetWindowTextW(hCheckAutoDetect, GetText(L"auto_detect").c_str());
    bool isServer = (IsDlgButtonChecked(hwnd, ID_RADIO_SERVER) == BST_CHECKED);
    ForceLabelUpdate(hwnd, hLblPath, isServer ? GetText(L"path_lbl_srv") : GetText(L"path_lbl_cli"));
    RedrawWindow(hwnd, NULL, NULL, RDW_INVALIDATE | RDW_ERASE | RDW_ALLCHILDREN | RDW_UPDATENOW);
}

void ShowLangMenu(HWND hwnd) {
    POINT pt;
    GetCursorPos(&pt);
    HMENU hMenu = CreatePopupMenu();
    AppendMenuW(hMenu, MF_STRING, ID_LANG_EN, L"English");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_RU, L"Русский");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_DE, L"Deutsch");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_ES, L"Español");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_FR, L"Français");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_PL, L"Polski");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_UA, L"Українська");
    AppendMenuW(hMenu, MF_STRING, ID_LANG_CN, L"中文");
    SetForegroundWindow(hwnd);
    TrackPopupMenu(hMenu, TPM_BOTTOMALIGN | TPM_LEFTALIGN, pt.x, pt.y, 0, hwnd, NULL);
    DestroyMenu(hMenu);
}

void BrowseFolder(HWND hwnd) {
    BROWSEINFOW bi = { 0 };
    bi.lpszTitle = L"Select folder";
    bi.ulFlags = BIF_RETURNONLYFSDIRS | BIF_NEWDIALOGSTYLE;
    LPITEMIDLIST pidl = SHBrowseForFolderW(&bi);
    if (pidl != 0) {
        wchar_t path[MAX_PATH];
        if (SHGetPathFromIDListW(pidl, path)) {
            SetWindowTextW(hEditPath, path);
            SaveSettings();
        }
        CoTaskMemFree(pidl);
    }
}

void BrowseFile(HWND hwnd) {
    OPENFILENAMEW ofn;
    wchar_t szFile[260] = { 0 };
    ZeroMemory(&ofn, sizeof(ofn));
    ofn.lStructSize = sizeof(ofn);
    ofn.hwndOwner = hwnd;
    ofn.lpstrFile = szFile;
    ofn.nMaxFile = sizeof(szFile);
    ofn.lpstrFilter = L"Jar Files\0*.jar\0All Files\0*.*\0";
    ofn.nFilterIndex = 1;
    ofn.Flags = OFN_PATHMUSTEXIST | OFN_FILEMUSTEXIST;
    if (GetOpenFileNameW(&ofn) == TRUE) {
        SetWindowTextW(hEditFile, szFile);
    }
}

void AutoDetectServer(HWND hwnd) {
    wchar_t path[MAX_PATH];
    GetWindowTextW(hEditPath, path, MAX_PATH);
    std::wstring wPath = path;
    if (wPath.empty()) return;

    std::wstring searchPath = wPath + L"\\*";
    WIN32_FIND_DATAW fd;
    HANDLE hFind = FindFirstFileW(searchPath.c_str(), &fd);

    std::wstring detectedType = L"";
    bool isServer = false;
    if (hFind != INVALID_HANDLE_VALUE) {
        do {
            if (fd.dwFileAttributes & FILE_ATTRIBUTE_DIRECTORY) continue;
            std::wstring fileName = fd.cFileName;
            std::transform(fileName.begin(), fileName.end(), fileName.begin(), ::towlower);

            if (fileName.find(L"fabric") != std::wstring::npos) {
                detectedType = L"Fabric";
                isServer = true;
                break;
            }
            else if (fileName.find(L"paper") != std::wstring::npos) {
                detectedType = L"Paper";
                isServer = true;
                break;
            }
            else if (fileName.find(L"bukkit") != std::wstring::npos) {
                detectedType = L"Bukkit";
                isServer = true;
                break;
            }
        } while (FindNextFileW(hFind, &fd));
        FindClose(hFind);
    }

    if (isServer) {
        CheckRadioButton(hwnd, ID_RADIO_SERVER, ID_RADIO_CLIENT, ID_RADIO_SERVER);
        ForceLabelUpdate(hwnd, hLblPath, GetText(L"path_lbl_srv"));
        LogMessage(hwnd, L"[AutoDetect] Detected " + detectedType + L" server.");
        MessageBoxW(hwnd, GetText(L"auto_detect_ok").c_str(), L"Auto Detect", MB_OK | MB_ICONINFORMATION);
    }
    else {
        LogMessage(hwnd, L"[AutoDetect] No known server jar found.");
        MessageBoxW(hwnd, GetText(L"auto_detect_fail").c_str(), L"Auto Detect", MB_OK | MB_ICONWARNING);
    }
}

std::wstring GetFileNameFromPath(const std::wstring& path) {
    size_t pos = path.find_last_of(L"\\/");
    return (pos != std::wstring::npos) ? path.substr(pos + 1) : path;
}

DWORD WINAPI InstallThreadProc(LPVOID lpParam) {
    InstallParams* params = (InstallParams*)lpParam;
    if (!params) return 0;
    std::wstring fileName = params->isDownload ? GetFileNameFromPath(params->url) : GetFileNameFromPath(params->localFile);
    std::wstring destPath = params->targetPath + L"\\" + fileName;
    bool success = false;

    LogMessage(params->hwnd, L"[Install] Starting...");

    if (params->isDownload) {
        HRESULT hr = URLDownloadToFileW(NULL, params->url.c_str(), destPath.c_str(), 0, NULL);
        if (hr == S_OK) success = true;
    }
    else {
        if (CopyFileW(params->localFile.c_str(), destPath.c_str(), FALSE) != 0) success = true;
    }

    if (success) {
        LogMessage(params->hwnd, L"[Install] Done: " + fileName);
        g_NotifyText = GetText(L"success") + L"\n" + fileName + L" " + GetText(L"to_folder") + L" " + params->targetPath;
    }
    else {
        LogMessage(params->hwnd, L"[Install] Failed: " + fileName);
        g_NotifyText = GetText(L"error");
    }
    g_NotifySuccess = success;

    PostMessageW(params->hwnd, WM_APP_INSTALL_DONE, success ? 1 : 0, 0);
    delete params;
    return 0;
}

void OnInstallClick(HWND hwnd) {
    if (g_IsInstalling) return;
    wchar_t path[MAX_PATH];
    GetWindowTextW(hEditPath, path, MAX_PATH);
    if (wcslen(path) == 0) {
        g_NotifyText = GetText(L"err_path");
        g_NotifySuccess = false;
        PostMessageW(hwnd, WM_APP_INSTALL_DONE, 0, 0);
        return;
    }
    int curTab = g_CurTab;
    InstallParams* params = new InstallParams();
    params->hwnd = hwnd;
    params->targetPath = path;

    if (curTab == 0) {
        int verIdx = (int)SendMessageW(hCombo, CB_GETCURSEL, 0, 0);
        if (verIdx == CB_ERR || g_AllVersions.empty()) { delete params; return; }

        bool isClient = (IsDlgButtonChecked(hwnd, ID_RADIO_CLIENT) == BST_CHECKED);
        int realIndex = -1, count = 0;
        for (size_t i = 0; i < g_AllVersions.size(); ++i) {
            if (isClient && !g_AllVersions[i].isClient) continue;
            if (g_ShowOnlyStable && !g_AllVersions[i].isStable) continue;
            if (count == verIdx) { realIndex = (int)i; break; }
            count++;
        }
        if (realIndex == -1) { delete params; return; }
        params->isDownload = true;
        params->url = g_AllVersions[realIndex].url;

        bool isServer = (IsDlgButtonChecked(hwnd, ID_RADIO_SERVER) == BST_CHECKED);
        if (isServer && g_AllVersions[realIndex].name.find(L"paper") != std::wstring::npos) {
            LogMessage(hwnd, L"[Warning] " + GetText(L"warn_paper_fabric"));
        }
    }
    else {
        wchar_t filePath[MAX_PATH];
        GetWindowTextW(hEditFile, filePath, MAX_PATH);
        if (wcslen(filePath) == 0) {
            g_NotifyText = GetText(L"err_file");
            g_NotifySuccess = false;
            PostMessageW(hwnd, WM_APP_INSTALL_DONE, 0, 0);
            delete params;
            return;
        }
        params->isDownload = false;
        params->localFile = filePath;
    }
    g_IsInstalling = true;
    EnableWindow(hBtnInstall, FALSE);
    SetWindowTextW(hBtnInstall, GetText(L"downloading").c_str());
    CreateThread(NULL, 0, InstallThreadProc, params, 0, NULL);
}

void UpdateVersionsList(HWND hwnd) {
    bool isClient = (IsDlgButtonChecked(hwnd, ID_RADIO_CLIENT) == BST_CHECKED);
    g_HasStableVersions = false;
    for (auto& v : g_AllVersions) {
        if (isClient && !v.isClient) continue;
        if (v.isStable) { g_HasStableVersions = true; break; }
    }

    ShowWindow(hCheckStable, SW_SHOW);
    EnableWindow(hCheckStable, g_HasStableVersions);

    if (!g_HasStableVersions) {
        g_ShowOnlyStable = false;
        SendMessageW(hCheckStable, BM_SETCHECK, BST_UNCHECKED, 0);
    }

    SendMessageW(hCombo, CB_RESETCONTENT, 0, 0);
    if (g_AllVersions.empty()) {
        SendMessageW(hCombo, CB_ADDSTRING, 0, (LPARAM)GetText(L"no_releases").c_str());
    }
    else {
        for (size_t i = 0; i < g_AllVersions.size(); ++i) {
            if (isClient && !g_AllVersions[i].isClient) continue;
            if (g_ShowOnlyStable && !g_AllVersions[i].isStable) continue;
            SendMessageW(hCombo, CB_ADDSTRING, 0, (LPARAM)g_AllVersions[i].name.c_str());
        }
    }
    if (SendMessageW(hCombo, CB_GETCOUNT, 0, 0) > 0) {
        SendMessageW(hCombo, CB_SETCURSEL, 0, 0);
    }
}

LRESULT CALLBACK NotifyWndProc(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    switch (msg) {
    case WM_ERASEBKGND: return 1;
    case WM_PAINT: {
        PAINTSTRUCT ps;
        HDC hdc = BeginPaint(hwnd, &ps);
        RECT rc;
        GetClientRect(hwnd, &rc);

        bool isDark = (g_Theme == 2) || (g_Theme == 0 && IsSystemDark());
        COLORREF bg = isDark ? RGB(45, 45, 45) : RGB(250, 250, 250);
        COLORREF accent = g_NotifySuccess ? RGB(34, 197, 94) : RGB(239, 68, 68);

        HBRUSH bgBrush = CreateSolidBrush(bg);
        FillRect(hdc, &rc, bgBrush);
        DeleteObject(bgBrush);

        HBRUSH accentBrush = CreateSolidBrush(accent);
        RECT accentRc = rc;
        accentRc.right = 4;
        FillRect(hdc, &accentRc, accentBrush);
        DeleteObject(accentBrush);

        SetBkMode(hdc, TRANSPARENT);
        SetTextColor(hdc, isDark ? RGB(240, 240, 240) : RGB(0, 0, 0));

        HFONT hFont = (HFONT)SendMessageW(GetParent(hwnd), WM_GETFONT, 0, 0);
        if (!hFont) hFont = (HFONT)GetStockObject(DEFAULT_GUI_FONT);
        HFONT oldFont = (HFONT)SelectObject(hdc, hFont);

        RECT textRect = rc;
        textRect.left += 15;
        textRect.right -= 10;
        DrawTextW(hdc, g_NotifyText.c_str(), -1, &textRect, DT_LEFT | DT_VCENTER | DT_WORDBREAK);

        SelectObject(hdc, oldFont);
        EndPaint(hwnd, &ps);
        return 0;
    }
    }
    return DefWindowProcW(hwnd, msg, wParam, lParam);
}

void ShowNotify(HWND hwnd) {
    if (hNotifyWnd) {
        DestroyWindow(hNotifyWnd);
        hNotifyWnd = NULL;
    }
    static bool classRegistered = false;
    if (!classRegistered) {
        WNDCLASSW wc = { 0 };
        wc.lpfnWndProc = NotifyWndProc;
        wc.hInstance = GetModuleHandle(NULL);
        wc.lpszClassName = L"NotifyOverlayClass";
        wc.hCursor = LoadCursor(NULL, IDC_ARROW);
        RegisterClassW(&wc);
        classRegistered = true;
    }

    hNotifyWnd = CreateWindowExW(0, L"NotifyOverlayClass", L"", WS_CHILD | WS_VISIBLE | WS_BORDER,
        440, 10, 300, 70, hwnd, NULL, GetModuleHandle(NULL), NULL);

    ShowWindow(hNotifyWnd, SW_SHOW);
    SetTimer(hwnd, ID_TIMER_NOTIFY, 3500, NULL);
}

LRESULT CALLBACK WndProc(HWND hwnd, UINT msg, WPARAM wParam, LPARAM lParam) {
    switch (msg) {
    case WM_CREATE: {
        hBtnTabDl = CreateWindowExW(0, L"BUTTON", g_TabDlBuf, WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 20, 60, 130, 30, hwnd, (HMENU)ID_TAB_DL, GetModuleHandle(NULL), NULL);
        hBtnTabPc = CreateWindowExW(0, L"BUTTON", g_TabPcBuf, WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 155, 60, 160, 30, hwnd, (HMENU)ID_TAB_PC, GetModuleHandle(NULL), NULL);

        hLblVer = CreateWindowExW(0, L"STATIC", GetText(L"ver_lbl").c_str(), WS_CHILD | WS_VISIBLE, 40, 110, 200, 20, hwnd, (HMENU)111, GetModuleHandle(NULL), NULL);
        hCombo = CreateWindowExW(0, WC_COMBOBOXW, L"", WS_CHILD | WS_VISIBLE | CBS_DROPDOWNLIST | WS_VSCROLL | WS_TABSTOP, 40, 130, 460, 300, hwnd, (HMENU)ID_COMBO_VERSION, GetModuleHandle(NULL), NULL);
        hCheckStable = CreateWindowExW(0, L"BUTTON", GetText(L"stable_only").c_str(), WS_CHILD | WS_VISIBLE | BS_AUTOCHECKBOX, 40, 370, 200, 20, hwnd, (HMENU)ID_CHECK_STABLE, GetModuleHandle(NULL), NULL);

        hLblFile = CreateWindowExW(0, L"STATIC", GetText(L"file_lbl").c_str(), WS_CHILD | WS_VISIBLE, 40, 110, 200, 20, hwnd, (HMENU)112, GetModuleHandle(NULL), NULL);
        hEditFile = CreateWindowExW(0, L"EDIT", L"", WS_CHILD | WS_VISIBLE | WS_BORDER | ES_AUTOHSCROLL, 40, 130, 380, 25, hwnd, (HMENU)ID_EDIT_FILE, GetModuleHandle(NULL), NULL);
        hBtnBrowseFile = CreateWindowExW(0, L"BUTTON", L"...", WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 430, 130, 70, 25, hwnd, (HMENU)ID_BTN_BROWSE_FILE, GetModuleHandle(NULL), NULL);

        hLblLoc = CreateWindowExW(0, L"STATIC", GetText(L"loc_lbl").c_str(), WS_CHILD | WS_VISIBLE, 40, 170, 200, 20, hwnd, (HMENU)113, GetModuleHandle(NULL), NULL);
        hRadioServer = CreateWindowExW(0, L"BUTTON", GetText(L"loc_srv").c_str(), WS_CHILD | WS_VISIBLE | BS_AUTORADIOBUTTON | WS_GROUP, 40, 190, 100, 20, hwnd, (HMENU)ID_RADIO_SERVER, GetModuleHandle(NULL), NULL);
        hRadioClient = CreateWindowExW(0, L"BUTTON", GetText(L"loc_cli").c_str(), WS_CHILD | WS_VISIBLE | BS_AUTORADIOBUTTON, 150, 190, 100, 20, hwnd, (HMENU)ID_RADIO_CLIENT, GetModuleHandle(NULL), NULL);

        CheckRadioButton(hwnd, ID_RADIO_SERVER, ID_RADIO_CLIENT, ID_RADIO_CLIENT);

        hLblPath = CreateWindowExW(0, L"STATIC", GetText(L"path_lbl_cli").c_str(), WS_CHILD | WS_VISIBLE, 40, 220, 200, 20, hwnd, (HMENU)114, GetModuleHandle(NULL), NULL);
        hEditPath = CreateWindowExW(0, L"EDIT", L"", WS_CHILD | WS_VISIBLE | WS_BORDER | ES_AUTOHSCROLL, 40, 240, 380, 25, hwnd, (HMENU)ID_EDIT_PATH, GetModuleHandle(NULL), NULL);

        hCheckAutoDetect = CreateWindowExW(0, L"BUTTON", GetText(L"auto_detect").c_str(), WS_CHILD | WS_VISIBLE | BS_AUTOCHECKBOX, 40, 270, 200, 25, hwnd, (HMENU)ID_CHECK_AUTO_DETECT, GetModuleHandle(NULL), NULL);
        if (g_AutoDetectEnabled) SendMessageW(hCheckAutoDetect, BM_SETCHECK, BST_CHECKED, 0);

        hBtnBrowse = CreateWindowExW(0, L"BUTTON", L"...", WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 430, 240, 70, 25, hwnd, (HMENU)ID_BTN_BROWSE, GetModuleHandle(NULL), NULL);

        hBtnInstall = CreateWindowExW(0, L"BUTTON", GetText(L"install").c_str(), WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 40, 315, 180, 35, hwnd, (HMENU)ID_BTN_INSTALL, GetModuleHandle(NULL), NULL);
        hBtnLang = CreateWindowExW(0, L"BUTTON", (L"🌐 " + g_CurrentLang).c_str(), WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 420, 10, 100, 30, hwnd, (HMENU)ID_BTN_LANG, GetModuleHandle(NULL), NULL);
        hBtnTheme = CreateWindowExW(0, L"BUTTON", L"💡", WS_CHILD | WS_VISIBLE | BS_OWNERDRAW, 370, 10, 40, 30, hwnd, (HMENU)ID_BTN_THEME, GetModuleHandle(NULL), NULL);

        hEditConsole = CreateWindowExW(0, L"EDIT", L"", WS_CHILD | WS_VISIBLE | WS_BORDER | ES_MULTILINE | ES_READONLY | WS_VSCROLL | ES_AUTOVSCROLL, 20, 430, 520, 150, hwnd, (HMENU)ID_EDIT_CONSOLE, GetModuleHandle(NULL), NULL);

        ShowWindow(hLblFile, SW_HIDE);
        ShowWindow(hEditFile, SW_HIDE);
        ShowWindow(hBtnBrowseFile, SW_HIDE);

        LoadSettings();
        ApplyTheme(hwnd);

        UpdateUILanguage(hwnd);
        UpdateVersionsList(hwnd);
        LogMessage(hwnd, GetText(L"console_init"));

        SetTimer(hwnd, ID_TIMER_FETCH_TIMEOUT, 12000, NULL);
        CreateThread(NULL, 0, FetchReleasesThread, hwnd, 0, NULL);
        return 0;
    }
    case WM_APP_LOG: {
        std::wstring* pMsg = (std::wstring*)lParam;
        if (pMsg) {
            int len = GetWindowTextLengthW(hEditConsole);
            SendMessageW(hEditConsole, EM_SETSEL, (WPARAM)len, (LPARAM)len);
            std::wstring text = *pMsg + L"\r\n";
            SendMessageW(hEditConsole, EM_REPLACESEL, FALSE, (LPARAM)text.c_str());
            SendMessageW(hEditConsole, EM_SCROLLCARET, 0, 0);
            delete pMsg;
        }
        return 0;
    }
    case WM_APP_RELEASES_LOADED: {
        KillTimer(hwnd, ID_TIMER_FETCH_TIMEOUT);
        if (wParam == 0) {
            LogMessage(hwnd, L"[Fetch] No releases found.");
            g_NotifyText = GetText(L"no_releases");
            g_NotifySuccess = false;
            ShowNotify(hwnd);
        }
        else {
            LogMessage(hwnd, L"[Fetch] Releases loaded successfully.");
        }
        UpdateVersionsList(hwnd);
        return 0;
    }
    case WM_APP_FETCH_ERROR: {
        KillTimer(hwnd, ID_TIMER_FETCH_TIMEOUT);
        g_NotifyText = GetText(L"load_error");
        LogMessage(hwnd, L"[Fetch] Error: " + g_NotifyText);
        g_NotifySuccess = false;
        ShowNotify(hwnd);
        UpdateVersionsList(hwnd);
        return 0;
    }
    case WM_TIMER: {
        if (wParam == ID_TIMER_FETCH_TIMEOUT) {
            KillTimer(hwnd, ID_TIMER_FETCH_TIMEOUT);
            g_bFetchCancelled = true;
            if (g_hRequest) { WinHttpCloseHandle(g_hRequest); g_hRequest = NULL; }
            if (g_hConnect) { WinHttpCloseHandle(g_hConnect); g_hConnect = NULL; }
            if (g_hSession) { WinHttpCloseHandle(g_hSession); g_hSession = NULL; }
            g_NotifyText = GetText(L"timeout");
            g_NotifySuccess = false;
            ShowNotify(hwnd);
            UpdateVersionsList(hwnd);
        }
        else if (wParam == ID_TIMER_NOTIFY) {
            KillTimer(hwnd, ID_TIMER_NOTIFY);
            if (hNotifyWnd) {
                DestroyWindow(hNotifyWnd);
                hNotifyWnd = NULL;
            }
        }
        return 0;
    }
    case WM_MEASUREITEM: {
        LPMEASUREITEMSTRUCT lpmis = (LPMEASUREITEMSTRUCT)lParam;
        if (lpmis->CtlID == ID_COMBO_VERSION) {
            lpmis->itemHeight = 24;
            return TRUE;
        }
        return FALSE;
    }
    case WM_DRAWITEM: {
        LPDRAWITEMSTRUCT lpDIS = (LPDRAWITEMSTRUCT)lParam;
        bool isDark = (g_Theme == 2) || (g_Theme == 0 && IsSystemDark());

        if (lpDIS->CtlID == ID_TAB_DL || lpDIS->CtlID == ID_TAB_PC) {
            bool isSelected = (g_CurTab == 0 && lpDIS->CtlID == ID_TAB_DL) || (g_CurTab == 1 && lpDIS->CtlID == ID_TAB_PC);
            COLORREF bg = isSelected ? (isDark ? RGB(60, 60, 60) : RGB(255, 255, 255)) : (isDark ? RGB(32, 32, 32) : RGB(240, 240, 240));
            COLORREF fg = isSelected ? g_TextColor : (isDark ? RGB(150, 150, 150) : RGB(100, 100, 100));

            HBRUSH hBrush = CreateSolidBrush(bg);
            FillRect(lpDIS->hDC, &lpDIS->rcItem, hBrush);
            DeleteObject(hBrush);

            if (isSelected) {
                HBRUSH accentBrush = CreateSolidBrush(isDark ? RGB(0, 150, 255) : RGB(0, 120, 215));
                RECT accentRc = lpDIS->rcItem;
                accentRc.top = accentRc.bottom - 3;
                FillRect(lpDIS->hDC, &accentRc, accentBrush);
                DeleteObject(accentBrush);
            }

            SetBkMode(lpDIS->hDC, TRANSPARENT);
            SetTextColor(lpDIS->hDC, fg);
            HFONT hFont = (HFONT)SendMessageW(hwnd, WM_GETFONT, 0, 0);
            if (!hFont) hFont = (HFONT)GetStockObject(DEFAULT_GUI_FONT);
            HFONT oldFont = (HFONT)SelectObject(lpDIS->hDC, hFont);
            wchar_t text[256];
            GetWindowTextW(lpDIS->hwndItem, text, 256);
            RECT rc = lpDIS->rcItem;
            DrawTextW(lpDIS->hDC, text, -1, &rc, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
            SelectObject(lpDIS->hDC, oldFont);
            return TRUE;
        }
        else if (lpDIS->CtlID == ID_BTN_INSTALL || lpDIS->CtlID == ID_BTN_LANG || lpDIS->CtlID == ID_BTN_THEME || lpDIS->CtlID == ID_BTN_BROWSE || lpDIS->CtlID == ID_BTN_BROWSE_FILE) {
            COLORREF bg = isDark ? RGB(60, 60, 60) : RGB(225, 225, 225);
            COLORREF fg = g_TextColor;
            if (lpDIS->CtlID == ID_BTN_INSTALL) {
                bg = isDark ? RGB(0, 150, 255) : RGB(0, 120, 215);
                fg = RGB(255, 255, 255);
            }
            if (lpDIS->itemState & ODS_SELECTED) {
                bg = isDark ? RGB(40, 40, 40) : RGB(200, 200, 200);
                if (lpDIS->CtlID == ID_BTN_INSTALL) bg = isDark ? RGB(0, 120, 204) : RGB(0, 96, 172);
            }
            HBRUSH hBrush = CreateSolidBrush(bg);
            FillRect(lpDIS->hDC, &lpDIS->rcItem, hBrush);
            DeleteObject(hBrush);

            if (lpDIS->CtlID != ID_BTN_INSTALL) {
                HPEN hPen = CreatePen(PS_SOLID, 1, isDark ? RGB(100, 100, 100) : RGB(180, 180, 180));
                HPEN oldPen = (HPEN)SelectObject(lpDIS->hDC, hPen);
                HBRUSH oldBrush = (HBRUSH)SelectObject(lpDIS->hDC, GetStockObject(NULL_BRUSH));
                Rectangle(lpDIS->hDC, lpDIS->rcItem.left, lpDIS->rcItem.top, lpDIS->rcItem.right, lpDIS->rcItem.bottom);
                SelectObject(lpDIS->hDC, oldBrush);
                SelectObject(lpDIS->hDC, oldPen);
                DeleteObject(hPen);
            }

            SetBkMode(lpDIS->hDC, TRANSPARENT);
            SetTextColor(lpDIS->hDC, fg);
            HFONT hFont = (HFONT)SendMessageW(hwnd, WM_GETFONT, 0, 0);
            if (!hFont) hFont = (HFONT)GetStockObject(DEFAULT_GUI_FONT);
            HFONT oldFont = (HFONT)SelectObject(lpDIS->hDC, hFont);
            wchar_t text[256];
            GetWindowTextW(lpDIS->hwndItem, text, 256);
            RECT rc = lpDIS->rcItem;
            DrawTextW(lpDIS->hDC, text, -1, &rc, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
            SelectObject(lpDIS->hDC, oldFont);
            return TRUE;
        }
        return FALSE;
    }
    case WM_CTLCOLORSTATIC: {
        HDC hdc = (HDC)wParam;
        SetTextColor(hdc, g_TextColor);
        SetBkMode(hdc, TRANSPARENT);
        return (INT_PTR)GetStockObject(HOLLOW_BRUSH);
    }
    case WM_CTLCOLOREDIT: {
        HDC hdc = (HDC)wParam;
        SetTextColor(hdc, g_EditTextColor);
        SetBkColor(hdc, g_EditBgColor);
        return (INT_PTR)g_hEditBgBrush;
    }
    case WM_CTLCOLORLISTBOX: {
        HDC hdc = (HDC)wParam;
        SetTextColor(hdc, g_EditTextColor);
        SetBkColor(hdc, g_EditBgColor);
        return (INT_PTR)g_hEditBgBrush;
    }
    case WM_COMMAND: {
        int wmId = LOWORD(wParam);
        if (wmId == ID_BTN_BROWSE) {
            BrowseFolder(hwnd);
            if (g_AutoDetectEnabled) AutoDetectServer(hwnd);
        }
        else if (wmId == ID_BTN_BROWSE_FILE) BrowseFile(hwnd);
        else if (wmId == ID_BTN_INSTALL) OnInstallClick(hwnd);
        else if (wmId == ID_BTN_LANG) ShowLangMenu(hwnd);
        else if (wmId == ID_CHECK_AUTO_DETECT) {
            g_AutoDetectEnabled = (IsDlgButtonChecked(hwnd, ID_CHECK_AUTO_DETECT) == BST_CHECKED);
            SaveSettings();
            if (g_AutoDetectEnabled) AutoDetectServer(hwnd);
        }
        else if (wmId == ID_BTN_THEME) {
            g_Theme = (g_Theme + 1) % 4;
            ApplyTheme(hwnd);
        }
        else if (wmId == ID_TAB_DL) {
            g_CurTab = 0;
            ShowWindow(hLblVer, SW_SHOW); ShowWindow(hCombo, SW_SHOW);
            ShowWindow(hCheckStable, SW_SHOW);
            EnableWindow(hCheckStable, g_HasStableVersions);
            ShowWindow(hLblFile, SW_HIDE); ShowWindow(hEditFile, SW_HIDE); ShowWindow(hBtnBrowseFile, SW_HIDE);
            InvalidateRect(hBtnTabDl, NULL, TRUE); InvalidateRect(hBtnTabPc, NULL, TRUE);
        }
        else if (wmId == ID_TAB_PC) {
            g_CurTab = 1;
            ShowWindow(hLblVer, SW_HIDE); ShowWindow(hCombo, SW_HIDE); ShowWindow(hCheckStable, SW_HIDE);
            ShowWindow(hLblFile, SW_SHOW); ShowWindow(hEditFile, SW_SHOW); ShowWindow(hBtnBrowseFile, SW_SHOW);
            InvalidateRect(hBtnTabDl, NULL, TRUE); InvalidateRect(hBtnTabPc, NULL, TRUE);
        }
        else if (wmId == ID_CHECK_STABLE) {
            g_ShowOnlyStable = (IsDlgButtonChecked(hwnd, ID_CHECK_STABLE) == BST_CHECKED);
            UpdateVersionsList(hwnd);
        }
        else if (wmId == ID_RADIO_SERVER || wmId == ID_RADIO_CLIENT) {
            UpdateVersionsList(hwnd);
            SetDefaultPath(hwnd);
            bool isServer = (IsDlgButtonChecked(hwnd, ID_RADIO_SERVER) == BST_CHECKED);
            ForceLabelUpdate(hwnd, hLblPath, isServer ? GetText(L"path_lbl_srv") : GetText(L"path_lbl_cli"));
        }
        else if (wmId == ID_LANG_EN) { g_CurrentLang = L"EN"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_RU) { g_CurrentLang = L"RU"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_DE) { g_CurrentLang = L"DE"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_ES) { g_CurrentLang = L"ES"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_FR) { g_CurrentLang = L"FR"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_PL) { g_CurrentLang = L"PL"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_UA) { g_CurrentLang = L"UA"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        else if (wmId == ID_LANG_CN) { g_CurrentLang = L"CN"; UpdateUILanguage(hwnd); UpdateVersionsList(hwnd); }
        return 0;
    }
    case WM_APP_INSTALL_DONE: {
        g_IsInstalling = false;
        EnableWindow(hBtnInstall, TRUE);
        SetWindowTextW(hBtnInstall, GetText(L"install").c_str());
        ShowNotify(hwnd);
        return 0;
    }
    case WM_ERASEBKGND: {
        HDC hdc = (HDC)wParam;
        RECT rect;
        GetClientRect(hwnd, &rect);
        if (g_Theme == 3) {
            TRIVERTEX vertex[2];
            vertex[0].x = 0; vertex[0].y = 0;
            vertex[0].Red = 245 << 8; vertex[0].Green = 240 << 8; vertex[0].Blue = 255 << 8;
            vertex[0].Alpha = 0x0000;

            vertex[1].x = rect.right; vertex[1].y = rect.bottom;
            vertex[1].Red = 200 << 8; vertex[1].Green = 180 << 8; vertex[1].Blue = 255 << 8;
            vertex[1].Alpha = 0x0000;

            GRADIENT_RECT gRect = { 0, 1 };
            GradientFill(hdc, vertex, 2, &gRect, 1, GRADIENT_FILL_RECT_H);
        }
        else {
            FillRect(hdc, &rect, g_hBgBrush);
        }
        return 1;
    }
    case WM_PAINT: {
        PAINTSTRUCT ps;
        HDC hdc = BeginPaint(hwnd, &ps);
        RECT rect;
        GetClientRect(hwnd, &rect);
        if (g_Theme == 3) {
            TRIVERTEX vertex[2];
            vertex[0].x = 0; vertex[0].y = 0;
            vertex[0].Red = 245 << 8; vertex[0].Green = 240 << 8; vertex[0].Blue = 255 << 8;
            vertex[0].Alpha = 0x0000;

            vertex[1].x = rect.right; vertex[1].y = rect.bottom;
            vertex[1].Red = 200 << 8; vertex[1].Green = 180 << 8; vertex[1].Blue = 255 << 8;
            vertex[1].Alpha = 0x0000;

            GRADIENT_RECT gRect = { 0, 1 };
            GradientFill(hdc, vertex, 2, &gRect, 1, GRADIENT_FILL_RECT_H);
        }
        else {
            FillRect(hdc, &rect, g_hBgBrush);
        }
        EndPaint(hwnd, &ps);
        return 0;
    }
    case WM_DESTROY:
        SaveSettings();
        g_bFetchCancelled = true;
        if (g_hRequest) WinHttpCloseHandle(g_hRequest);
        if (g_hConnect) WinHttpCloseHandle(g_hConnect);
        if (g_hSession) WinHttpCloseHandle(g_hSession);
        if (g_hBgBrush) DeleteObject(g_hBgBrush);
        if (g_hEditBgBrush) DeleteObject(g_hEditBgBrush);
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(hwnd, msg, wParam, lParam);
}

int WINAPI wWinMain(_In_ HINSTANCE hInstance, _In_opt_ HINSTANCE hPrevInstance, _In_ LPWSTR pCmdLine, _In_ int nCmdShow) {
    INITCOMMONCONTROLSEX icex;
    icex.dwSize = sizeof(INITCOMMONCONTROLSEX);
    icex.dwICC = ICC_TAB_CLASSES | ICC_STANDARD_CLASSES | ICC_PROGRESS_CLASS;
    InitCommonControlsEx(&icex);
    WNDCLASSW wc = { 0 };
    wc.lpfnWndProc = WndProc;
    wc.hInstance = hInstance;
    wc.lpszClassName = L"InstallerWindowClass";
    wc.hCursor = LoadCursor(NULL, IDC_ARROW);
    wc.hbrBackground = (HBRUSH)(COLOR_WINDOW + 1);
    wc.hIcon = LoadIcon(hInstance, MAKEINTRESOURCE(101));
    RegisterClassW(&wc);

    HWND hwnd = CreateWindowExW(0, L"InstallerWindowClass", L"ItemStacks Installer", WS_OVERLAPPEDWINDOW ^ WS_THICKFRAME ^ WS_MAXIMIZEBOX, CW_USEDEFAULT, CW_USEDEFAULT, 600, 640, NULL, NULL, hInstance, NULL);
    ShowWindow(hwnd, nCmdShow);
    UpdateWindow(hwnd);
    MSG msg;
    while (GetMessage(&msg, NULL, 0, 0)) {
        TranslateMessage(&msg);
        DispatchMessage(&msg);
    }
    return (int)msg.wParam;
}
/*
 * EPSystem - ESP32-CAM Security System
 * Berdasarkan kode RFID yang sudah berjalan
 */

#include "soc/soc.h"
#include "soc/rtc_cntl_reg.h"

#include <WiFi.h>
#include <WiFiManager.h>
#include <HTTPClient.h>
#include <WebServer.h>
#include <SPI.h>
#include <MFRC522.h>
#include "esp_camera.h"
#include "base64.h"

// ================= FIREBASE =================
#define FIREBASE_HOST "epsystem-970c2-default-rtdb.asia-southeast1.firebasedatabase.app"
#define FIREBASE_URL_LOGS    "https://" FIREBASE_HOST "/logs.json"
#define FIREBASE_URL_STATUS  "https://" FIREBASE_HOST "/status.json"
#define FIREBASE_URL_DOOR    "https://" FIREBASE_HOST "/door.json"
#define FIREBASE_URL_COMMAND "https://" FIREBASE_HOST "/command.json"

// ================= PIN =================
#define RELAY_PIN    16
#define LED_FLASH    4

#define SS_PIN       15
#define SCK_PIN      14
#define MOSI_PIN     13
#define MISO_PIN     12

// Relay: LOW=locked, HIGH=unlocked (pulse)
#define RELAY_LOCKED   LOW
#define RELAY_UNLOCKED HIGH

// ================= CAMERA =================
#define PWDN_GPIO_NUM     32
#define RESET_GPIO_NUM    -1
#define XCLK_GPIO_NUM      0
#define SIOD_GPIO_NUM     26
#define SIOC_GPIO_NUM     27
#define Y9_GPIO_NUM       35
#define Y8_GPIO_NUM       34
#define Y7_GPIO_NUM       39
#define Y6_GPIO_NUM       36
#define Y5_GPIO_NUM       21
#define Y4_GPIO_NUM       19
#define Y3_GPIO_NUM       18
#define Y2_GPIO_NUM        5
#define VSYNC_GPIO_NUM    25
#define HREF_GPIO_NUM     23
#define PCLK_GPIO_NUM     22

// ================= OBJECTS =================
MFRC522 mfrc522(SS_PIN, -1);  // RST tidak dipakai (-1)
WebServer server(80);
WiFiManager wifiManager;

// ================= AUTHORIZED RFID =================
const byte authorizedUID[4] = {0x31, 0x51, 0xD5, 0x16};

// ================= STATE =================
volatile bool doorLocked = true;
bool relayActive = false;
unsigned long relayOnTime = 0;
const unsigned long relayPulseMs = 3000;  // Durasi unlock (ms)

String deviceIP = "";
unsigned long lastStatusUpdate = 0;
unsigned long lastCommandCheck = 0;
bool commandProcessed = false;

// ================= RELAY =================
void unlockDoor() {
  digitalWrite(RELAY_PIN, RELAY_UNLOCKED);
  relayOnTime = millis();
  relayActive = true;
  doorLocked = false;
  Serial.println("[RELAY] UNLOCKED");
}

void lockDoor() {
  digitalWrite(RELAY_PIN, RELAY_LOCKED);
  relayActive = false;
  doorLocked = true;
  Serial.println("[RELAY] LOCKED");
}

// ================= CAMERA =================
bool initCamera() {
  camera_config_t config;
  config.ledc_channel = LEDC_CHANNEL_0;
  config.ledc_timer = LEDC_TIMER_0;
  config.pin_d0 = Y2_GPIO_NUM;
  config.pin_d1 = Y3_GPIO_NUM;
  config.pin_d2 = Y4_GPIO_NUM;
  config.pin_d3 = Y5_GPIO_NUM;
  config.pin_d4 = Y6_GPIO_NUM;
  config.pin_d5 = Y7_GPIO_NUM;
  config.pin_d6 = Y8_GPIO_NUM;
  config.pin_d7 = Y9_GPIO_NUM;
  config.pin_xclk = XCLK_GPIO_NUM;
  config.pin_pclk = PCLK_GPIO_NUM;
  config.pin_vsync = VSYNC_GPIO_NUM;
  config.pin_href = HREF_GPIO_NUM;
  config.pin_sscb_sda = SIOD_GPIO_NUM;
  config.pin_sscb_scl = SIOC_GPIO_NUM;
  config.pin_pwdn = PWDN_GPIO_NUM;
  config.pin_reset = RESET_GPIO_NUM;
  config.xclk_freq_hz = 20000000;
  config.pixel_format = PIXFORMAT_JPEG;
  config.frame_size = FRAMESIZE_VGA;
  config.jpeg_quality = 12;
  config.fb_count = 2;
  
  if (esp_camera_init(&config) != ESP_OK) {
    Serial.println("[CAM] FAILED");
    return false;
  }
  Serial.println("[CAM] OK");
  return true;
}

// ================= WIFI =================
void setupWiFi() {
  wifiManager.setConfigPortalTimeout(180);
  if (!wifiManager.autoConnect("EPSystem-Setup", "epsystem123")) {
    ESP.restart();
  }
  deviceIP = WiFi.localIP().toString();
  Serial.println("[WIFI] " + deviceIP);
}

// ================= HTTP =================
void handleRoot() {
  String html = R"(<!DOCTYPE html><html><head>
<meta name='viewport' content='width=device-width,initial-scale=1'>
<meta http-equiv='refresh' content='5'>
<title>EPSystem</title>
<style>
body{background:#000;color:#fff;font-family:Arial;text-align:center;padding:20px}
img{max-width:100%;border-radius:10px}
.s{padding:20px;border-radius:15px;margin:15px 0;font-size:22px}
.l{background:#10B981}.u{background:#EF4444}
.b{padding:15px 40px;border:none;border-radius:30px;font-size:18px;margin:10px;cursor:pointer}
</style></head><body>
<h1>EPSystem</h1>
<img src='/capture'>
<div class='s )" + String(doorLocked ? "l'>TERKUNCI" : "u'>TERBUKA") + R"(</div>
<button class='b' style='background:#10B981;color:#fff' onclick="fetch('/lock').then(()=>location.reload())">KUNCI</button>
<button class='b' style='background:#EF4444;color:#fff' onclick="fetch('/unlock').then(()=>location.reload())">BUKA</button>
<p style='color:#666'>)" + deviceIP + R"(</p>
</body></html>)";
  server.send(200, "text/html", html);
}

void handleCapture() {
  camera_fb_t *fb = esp_camera_fb_get();
  if (!fb) { server.send(500, "text/plain", "Error"); return; }
  server.send_P(200, "image/jpeg", (const char*)fb->buf, fb->len);
  esp_camera_fb_return(fb);
}

void handleStream() {
  WiFiClient client = server.client();
  client.print("HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace; boundary=f\r\n\r\n");
  while (client.connected()) {
    camera_fb_t *fb = esp_camera_fb_get();
    if (fb) {
      client.printf("--f\r\nContent-Type: image/jpeg\r\nContent-Length: %d\r\n\r\n", fb->len);
      client.write(fb->buf, fb->len);
      client.print("\r\n");
      esp_camera_fb_return(fb);
    }
    delay(100);
  }
}

void handleLock() {
  lockDoor();
  sendLog("DOOR_LOCKED", "HTTP");
  updateDoorStatus();
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", "{\"locked\":true}");
}

void handleUnlock() {
  unlockDoor();
  sendLog("DOOR_OPENED", "HTTP");
  updateDoorStatus();
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", "{\"locked\":false}");
}

void handleStatus() {
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.send(200, "application/json", 
    "{\"locked\":" + String(doorLocked ? "true" : "false") + ",\"ip\":\"" + deviceIP + "\"}");
}

// ================= FIREBASE =================
void sendLog(const String &type, const String &msg) {
  if (WiFi.status() != WL_CONNECTED) return;
  HTTPClient http;
  http.setTimeout(5000);
  http.begin(FIREBASE_URL_LOGS);
  http.addHeader("Content-Type", "application/json");
  http.POST("{\"type\":\"" + type + "\",\"message\":\"" + msg + 
            "\",\"timestamp\":{\"sv\":\"timestamp\"},\"userId\":\"ESP32\"}");
  http.end();
}

void updateStatus() {
  if (WiFi.status() != WL_CONNECTED) return;
  HTTPClient http;
  http.setTimeout(5000);
  http.begin(FIREBASE_URL_STATUS);
  http.addHeader("Content-Type", "application/json");
  http.PUT("{\"online\":true,\"ip\":\"" + deviceIP + "\",\"locked\":" + 
           String(doorLocked ? "true" : "false") + "}");
  http.end();
}

void updateDoorStatus() {
  if (WiFi.status() != WL_CONNECTED) return;
  HTTPClient http;
  http.setTimeout(5000);
  http.begin(FIREBASE_URL_DOOR);
  http.addHeader("Content-Type", "application/json");
  http.PUT("{\"locked\":" + String(doorLocked ? "true" : "false") + "}");
  http.end();
}

void checkCommand() {
  if (WiFi.status() != WL_CONNECTED || commandProcessed) return;
  HTTPClient http;
  http.setTimeout(5000);
  http.begin(FIREBASE_URL_COMMAND);
  if (http.GET() == 200) {
    String r = http.getString();
    if (r.indexOf("UNLOCK") >= 0 && doorLocked) {
      unlockDoor();
      sendLog("DOOR_OPENED", "APP");
      updateDoorStatus();
      commandProcessed = true;
    }
    else if (r.indexOf("LOCK") >= 0 && !doorLocked) {
      lockDoor();
      sendLog("DOOR_LOCKED", "APP");
      updateDoorStatus();
      commandProcessed = true;
    }
  }
  http.end();
}

void clearCommand() {
  HTTPClient http;
  http.begin(FIREBASE_URL_COMMAND);
  http.addHeader("Content-Type", "application/json");
  http.PUT("null");
  http.end();
}

// ================= SETUP =================
void setup() {
  WRITE_PERI_REG(RTC_CNTL_BROWN_OUT_REG, 0);
  
  // Relay default LOW (LOCKED)
  pinMode(RELAY_PIN, OUTPUT);
  digitalWrite(RELAY_PIN, RELAY_LOCKED);
  
  // LED off
  pinMode(LED_FLASH, OUTPUT);
  digitalWrite(LED_FLASH, LOW);
  
  delay(300);  // Stabilisasi boot (dari kode yang berhasil)
  
  Serial.begin(115200);
  Serial.println("\n=== EPSystem ===");
  
  // SPI & RFID (seperti kode yang berhasil)
  SPI.begin(SCK_PIN, MISO_PIN, MOSI_PIN, SS_PIN);
  mfrc522.PCD_Init();
  Serial.println("[RFID] Init");
  
  // Camera
  initCamera();
  
  // WiFi
  setupWiFi();
  
  // HTTP Server
  server.on("/", handleRoot);
  server.on("/capture", handleCapture);
  server.on("/stream", handleStream);
  server.on("/lock", handleLock);
  server.on("/unlock", handleUnlock);
  server.on("/status", handleStatus);
  server.begin();
  
  clearCommand();
  updateStatus();
  updateDoorStatus();
  sendLog("DEVICE_ONLINE", deviceIP);
  
  Serial.println("http://" + deviceIP);
}

// ================= LOOP =================
void loop() {
  unsigned long now = millis();
  
  server.handleClient();
  
  // Auto-lock setelah pulse duration
  if (relayActive && (now - relayOnTime >= relayPulseMs)) {
    lockDoor();
    updateDoorStatus();
    commandProcessed = false;
  }
  
  // RFID (seperti kode yang berhasil)
  if (mfrc522.PICC_IsNewCardPresent() && mfrc522.PICC_ReadCardSerial()) {
    bool valid = true;
    String uid = "";
    for (byte i = 0; i < 4; i++) {
      if (mfrc522.uid.uidByte[i] != authorizedUID[i]) valid = false;
      uid += String(mfrc522.uid.uidByte[i], HEX);
      if (i < 3) uid += ":";
    }
    Serial.println("[RFID] " + uid + (valid ? " OK" : " DENIED"));
    
    if (valid && doorLocked) {
      unlockDoor();
      sendLog("ACCESS_GRANTED", uid);
      updateDoorStatus();
    } else if (!valid) {
      sendLog("ACCESS_DENIED", uid);
    }
    
    mfrc522.PICC_HaltA();
    mfrc522.PCD_StopCrypto1();
  }
  
  
  // Firebase command
  if (now - lastCommandCheck > 1000) {
    lastCommandCheck = now;
    checkCommand();
  }
  
  // Status update
  if (now - lastStatusUpdate > 30000) {
    lastStatusUpdate = now;
    updateStatus();
  }
  
  yield();
}

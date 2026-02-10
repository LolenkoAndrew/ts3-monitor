# TS3 Monitor

A lightweight, self-hosted web dashboard for tracking TeamSpeak 3 server statistics.

I originally built this as a fun hobby project for me and my friends to track our own activity and see who spends the
most time online. It acts as a TS3 bot that sits in your server, silently recording user sessions and channel history,
then presents it in a clean web interface.

## What it does

* **Real-time Dashboard:** See who is online right now.
* **User Profiles:** Track total online time, session history, and favorite channels.
* **Achievements:** Fun badges for users based on their activity (e.g., "Night Owl", "Weekend Warrior").
* **Heatmaps & Graphs:** Visualise server peak times and see who plays with whom.
* **Admin Tools:** Poke everyone, broadcast messages, or send modal alerts directly from the web.
* **Time Machine:** Look back at exactly who was online at any specific date and time.
* **Multi-language:** Supports English and Ukrainian out of the box.

## Privacy & Disclaimer

**Please read before using:**
This bot collects and stores information about users on your TeamSpeak server, including:

* Nicknames and Unique IDs (UUIDs)
* Connection timestamps (Join/Leave times)
* Channel history
* Country of origin (based on IP)

Since this stores user data, **please check your local laws (such as GDPR in Europe)** before running this publicly. You
are responsible for informing your users that their activity is being logged.

## Tech Stack

* **Java 25** (Bleeding edge!)
* **Spring Boot 3.4.2**
* **SQLite** (No complex database setup required)
* **Thymeleaf** (Server-side rendering)
* **TeamSpeak3 Java API**

## Setup

1. **Requirements:**
    * JDK 25 installed.
    * A running TeamSpeak 3 Server.
    * A ServerQuery login (created via your TS3 client: Tools -> ServerQuery Login).

2. **Configuration:**
   Open `src/main/resources/application.properties` and update the TS3 settings:
   ```properties
   ts3.host=127.0.0.1
   ts3.username=serveradmin
   ts3.password=your_query_password
   ts3.nickname=StatsBot
   ```

   Also set your admin panel credentials:
   ```properties
   app.admin.username=admin
   app.admin.password=secret
   ```

3. **Run:**
   ```bash
   mvn clean install
   java -jar target/ts3-monitor-2.0.0.jar
   ```

4. **Access:**
   Go to `http://localhost:8080`.

## Notes

* The bot needs to be online to record stats. If the TS3 server restarts, the bot will automatically try to reconnect.
* Data is stored in `ts3stats.db` in the root directory. Back this file up if you want to save your history.

## License

MIT. Feel free to fork and modify.
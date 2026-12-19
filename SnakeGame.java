import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.Random;
import javax.sound.sampled.*;
import javax.swing.*;

public class SnakeGame extends JFrame {
    static final String DB = "jdbc:mysql://localhost:3306/snakegame";
    static final String USER = "root";
    static final String PASS = "root";
    CardLayout cards = new CardLayout();
    JPanel main = new JPanel(cards);
    String player = "";
    GamePanel game;
    Clip backgroundMusic;
    Clip eatSound;
    Clip specialSound;
    Clip dieSound;
    SnakeGame() {
        setTitle("Snake Game");
        setSize(600, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setResizable(false);
        main.add(new Menu(), "menu");
        add(main);
        database();
        loadSounds();
        setVisible(true);
    }

    public static void main(String[] args) {
        new SnakeGame();
    }

    void loadSounds() {
        backgroundMusic = loadSound("bgm.wav");
        eatSound = loadSound("eat.wav");
        specialSound = loadSound("special.wav");
        dieSound = loadSound("die.wav");
    }

    Clip loadSound(String fileName) {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(new File(fileName))) {
            Clip sound = AudioSystem.getClip();
            sound.open(audio);
            return sound;
        } catch (Exception e) {
            System.out.println("Could not load " + new File(fileName).getAbsolutePath() + ": " + e.getMessage());
            return null;
        }
    }

    void playBackgroundMusic() {
        if (backgroundMusic != null) backgroundMusic.loop(Clip.LOOP_CONTINUOUSLY);
    }

    void pauseBackgroundMusic() {
        if (backgroundMusic != null) backgroundMusic.stop();
    }

    void stopBackgroundMusic() {
        if (backgroundMusic != null) {
            backgroundMusic.stop();
            backgroundMusic.setFramePosition(0);
        }
    }

    void playSound(Clip sound) {
        if (sound != null) {
            sound.stop();
            sound.setFramePosition(0);
            sound.start();
        }
    }

    Connection connect() throws SQLException {
        return DriverManager.getConnection(DB, USER, PASS);
    }

    void database() {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS users(" + "user_id VARCHAR(50) PRIMARY KEY)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS scores(" + "id INT AUTO_INCREMENT PRIMARY KEY," + "user_id VARCHAR(50),"
                + "score INT," + "mode VARCHAR(20)," + "level VARCHAR(20))");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Database Error:\n" + e.getMessage());
        }
    }

    ArrayList<String> users() {
        ArrayList<String> list = new ArrayList<>();
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT user_id FROM users ORDER BY user_id")) {
            while (r.next()) list.add(r.getString(1));
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage());
        }
        return list;
    }

    String chooseUser() {
        DefaultListModel<String> model = new DefaultListModel<>();
        for (String u : users()) model.addElement(u);
        JList<String> list = new JList<>(model);
        list.setFont(new Font("Arial", Font.PLAIN, 18));
        JButton add = new JButton("ADD");
        JButton start = new JButton("START");
        JPanel panel = new JPanel(new BorderLayout());
        JPanel buttons = new JPanel();
        buttons.add(add);
        buttons.add(start);
        panel.add(new JScrollPane(list), BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        JDialog dialog = new JDialog(this, "SELECT USER", true);
        dialog.setSize(350, 400);
        dialog.setLocationRelativeTo(this);
        dialog.add(panel);
        final String[] selected = {
            null
        };
        add.addActionListener(e -> {
            String name = JOptionPane.showInputDialog(dialog, "Enter User ID:");
            if (name == null || name.trim().isEmpty()) return;
            name = name.trim();
            try (Connection c = connect(); PreparedStatement ps = c.prepareStatement("INSERT INTO users VALUES(?)")) {
                ps.setString(1, name);
                ps.executeUpdate();
                model.addElement(name);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "User already exists.");
            }
        });
        start.addActionListener(e -> {
            selected[0] = list.getSelectedValue();
            if (selected[0] != null) dialog.dispose();
        });
        dialog.setVisible(true);
        return selected[0];
    }

    void saveScore() {
        if (player.isEmpty() || game == null) return;
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement("INSERT INTO scores" + "(user_id,score,mode,level)"
            + " VALUES(?,?,?,?)")) {
            ps.setString(1, player);
            ps.setInt(2, game.score);
            ps.setString(3, game.mode);
            ps.setString(4, game.level);
            ps.executeUpdate();
        } catch (Exception e) {
            System.out.println("Score could not be saved.");
        }
    }

    void highScores() {
        String text = "USER              SCORE       MODE       LEVEL\n" + "------------------------------------------------\n";
        try (Connection c = connect(); Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT s.user_id,s.score,s.mode,s.level "
            + "FROM scores s JOIN " + "(SELECT user_id,MAX(score) best " + "FROM scores GROUP BY user_id) h "
            + "ON s.user_id=h.user_id " + "AND s.score=h.best " + "ORDER BY s.score DESC")) {
            while (r.next()) {
                text += String.format("%-18s %-10d %-10s %-10s%n", r.getString(1), r.getInt(2), r.getString(3),
                    r.getString(4));
            }
        } catch (Exception e) {
            text += "\nNo scores available.";
        }
        JTextArea area = new JTextArea(text);
        area.setFont(new Font("Monospaced", Font.PLAIN, 14));
        area.setEditable(false);
        JOptionPane.showMessageDialog(this, area, "HIGH SCORES", JOptionPane.INFORMATION_MESSAGE);
    }

    File saveFile() {
        File folder = new File("saves");
        if (!folder.exists()) folder.mkdir();
        return new File(folder, "save_" + player + ".txt");
    }

    void saveGame() {
        if (player.isEmpty() || game == null) return;
        try (PrintWriter w = new PrintWriter(saveFile())) {
            w.println(player);
            w.println(game.mode);
            w.println(game.level);
            w.println(game.score);
            w.println(game.length);
            w.println(game.direction);
            for (int i = 0; i<game.length; i++) {
                w.println(game.x[i]);
                w.println(game.y[i]);
            }
            w.println(game.foodX);
            w.println(game.foodY);
            w.println(game.special);
            w.println(game.specialX);
            w.println(game.specialY);
            w.println(game.specialTime);
            JOptionPane.showMessageDialog(this, "Game Saved");
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Save failed.");
        }
    }

    void loadGame() {
        String oldPlayer = player;
        player = chooseUser();
        if (player == null) {
            player = oldPlayer;
            return;
        }

        File file = saveFile();
        if (!file.exists()) {
            JOptionPane.showMessageDialog(this, "No saved game for " + player);
            return;
        }
        try (BufferedReader r = new BufferedReader(new FileReader(file))) {
            if (!player.equals(r.readLine())) {
                JOptionPane.showMessageDialog(this, "Save belongs to another user.");
                return;
            }

            String mode = r.readLine();
            String level = r.readLine();
            int score = Integer.parseInt(r.readLine());
            int length = Integer.parseInt(r.readLine());
            char direction = r.readLine().charAt(0);
            game = new GamePanel(mode, level);
            game.score = score;
            game.length = length;
            game.direction = direction;
            for (int i = 0; i<length; i++) {
                game.x[i] = Integer.parseInt(r.readLine());
                game.y[i] = Integer.parseInt(r.readLine());
            }
            game.foodX = Integer.parseInt(r.readLine());
            game.foodY = Integer.parseInt(r.readLine());
            game.special = Boolean.parseBoolean(r.readLine());
            game.specialX = Integer.parseInt(r.readLine());
            game.specialY = Integer.parseInt(r.readLine());
            game.specialTime = Integer.parseInt(r.readLine());
            game.updateScore();
            game.startTimer();
            main.add(game, "game");
            cards.show(main, "game");
            game.requestFocusInWindow();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Load failed.");
        }
    }

    void deleteSave() {
        String oldPlayer = player;
        player = chooseUser();
        if (player == null) {
            player = oldPlayer;
            return;
        }

        File file = saveFile();
        if (!file.exists()) {
            JOptionPane.showMessageDialog(this, "No saved game found.");
            return;
        }

        int answer = JOptionPane.showConfirmDialog(this, "Delete saved game for " + player + "?", "DELETE SAVE",
            JOptionPane.YES_NO_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            JOptionPane.showMessageDialog(this, file.delete() ? "Saved game deleted." : "Could not delete save.");
        }
    }

    void newGame() {
        player = chooseUser();
        if (player == null) return;
        String[] modes = {
            "CLASSIC", "WRAP", "WALLS"
        };
        String[] levels = {
            "EASY", "NORMAL", "HARD"
        };
        int m = JOptionPane.showOptionDialog(this, "Choose Mode", "MODE", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
            null, modes, modes[0]);
        if (m<0) return;
        int l = JOptionPane.showOptionDialog(this, "Choose Difficulty", "LEVEL", JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE, null, levels, levels[1]);
        if (l<0) return;
        if (game != null) game.stopTimers();
        game = new GamePanel(modes[m], levels[l]);
        main.add(game, "game");
        cards.show(main, "game");
        game.requestFocusInWindow();
    }

    void showMenu() {
        if (game != null) game.stopTimers();
        cards.show(main, "menu");
    }

    class Menu extends JPanel {
        Menu() {
            setLayout(null);
            JButton play = new JButton("PLAY");
            JButton load = new JButton("LOAD GAME");
            JButton high = new JButton("HIGH SCORE");
            JButton delete = new JButton("DELETE SAVE");
            JButton exit = new JButton("EXIT");
            JButton[] buttons = {
                play, load, high, delete, exit
            };
            for (int i = 0; i<buttons.length; i++) {
                buttons[i].setBounds(200, 220 + i * 60, 200, 50);
                add(buttons[i]);
            }
            play.addActionListener(e -> newGame());
            load.addActionListener(e -> loadGame());
            high.addActionListener(e -> highScores());
            delete.addActionListener(e -> deleteSave());
            exit.addActionListener(e -> System.exit(0));
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(new Color(0, 70, 35));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(Color.WHITE);
            g.setFont(new Font("Georgia", Font.BOLD, 55));
            g.drawString("SNAKE GAME", 135, 150);
        }
    }

    class GamePanel extends JPanel implements KeyListener, ActionListener {
        final int W = 595;
        final int H = 525;
        final int SIZE = 35;
        int[] x = new int[400];
        int[] y = new int[400];
        int length = 3;
        int foodX;
        int foodY;
        int specialX;
        int specialY;
        int specialTime = 7;
        int score = 0;
        boolean special = false;
        boolean running = true;
        boolean won = false;
        boolean paused = false;
        String mode;
        String level;
        char direction = 'R';
        javax.swing.Timer timer;
        javax.swing.Timer specialTimer;
        Random random = new Random();
        ArrayList<Rectangle> walls = new ArrayList<>();
        Image background;
        Image snakeHead;
        Image apple;
        JPanel bottomPanel;
        JLabel scoreLabel;
        JButton pauseButton;
        GamePanel(String mode, String level) {
            this.mode = mode;
            this.level = level;
            setPreferredSize(new Dimension(W, 570));
            setLayout(null);
            setFocusable(true);
            addKeyListener(this);
            background = new ImageIcon("Background.png").getImage();
            snakeHead = new ImageIcon("SnakeHead.png").getImage();
            apple = new ImageIcon("Apple.jpg.png").getImage();
            bottomPanel = new JPanel(new BorderLayout());
            bottomPanel.setBounds(0, 525, W, 45);
            bottomPanel.setBackground(new Color(0, 70, 35));
            scoreLabel = new JLabel();
            scoreLabel.setForeground(Color.WHITE);
            scoreLabel.setFont(new Font("Arial", Font.BOLD, 16));
            scoreLabel.setHorizontalAlignment(SwingConstants.CENTER);
            pauseButton = new JButton("PAUSE");
            pauseButton.setPreferredSize(new Dimension(110, 45));
            pauseButton.setFont(new Font("Arial", Font.BOLD, 16));
            pauseButton.setForeground(Color.WHITE);
            pauseButton.setBackground(new Color(0, 70, 35));
            pauseButton.setBorderPainted(false);
            pauseButton.setFocusPainted(false);
            pauseButton.setOpaque(true);
            pauseButton.setFocusable(false);
            pauseButton.addActionListener(e -> pauseGame());
            bottomPanel.add(scoreLabel, BorderLayout.CENTER);
            bottomPanel.add(pauseButton, BorderLayout.EAST);
            add(bottomPanel);
            makeWalls();
            startGame();
        }

        int speed() {
            if (level.equals("EASY")) return 180;
            if (level.equals("HARD")) return 80;
            return 120;
        }

        void updateScore() {
            scoreLabel.setText("Score: " + score + "     Mode: " + mode + "     Level: " + level);
        }

        void startGame() {
            x[0] = 315;
            y[0] = 280;
            x[1] = 280;
            y[1] = 280;
            x[2] = 245;
            y[2] = 280;
            length = 3;
            score = 0;
            direction = 'R';
            running = true;
            won = false;
            paused = false;
            special = false;
            bottomPanel.setVisible(true);
            pauseButton.setText("PAUSE");
            makeFood();
            updateScore();
            SnakeGame.this.playBackgroundMusic();
            startTimer();
            requestFocusInWindow();
        }

        void startTimer() {
            if (timer != null) timer.stop();
            timer = new javax.swing.Timer(speed(), this);
            timer.start();
        }

        void pauseGame() {
            if (!running) return;
            if (!paused) {
                paused = true;
                timer.stop();
                SnakeGame.this.pauseBackgroundMusic();
                if (specialTimer != null) specialTimer.stop();
                pauseButton.setText("RESUME");
                showPauseMenu();
            } else {
                continueGame();
            }
        }

        void continueGame() {
            paused = false;
            pauseButton.setText("PAUSE");
            timer.start();
            SnakeGame.this.playBackgroundMusic();
            if (special) startSpecialTimer();
            requestFocusInWindow();
        }

        void showPauseMenu() {
            JButton continueButton = new JButton("CONTINUE");
            JButton saveButton = new JButton("SAVE GAME");
            JButton menuButton = new JButton("MAIN MENU");
            JPanel panel = new JPanel(new GridLayout(3, 1, 10, 10));
            panel.setBorder(BorderFactory.createEmptyBorder(15, 30, 15, 30));
            panel.add(continueButton);
            panel.add(saveButton);
            panel.add(menuButton);
            JDialog dialog = new JDialog(SnakeGame.this, "GAME PAUSED", true);
            dialog.setSize(300, 230);
            dialog.setLocationRelativeTo(SnakeGame.this);
            dialog.add(panel);
            continueButton.addActionListener(e -> {
                dialog.dispose();
                continueGame();
            });
            saveButton.addActionListener(e -> saveGame());
            menuButton.addActionListener(e -> {
                dialog.dispose();
                SnakeGame.this.showMenu();
            });
            dialog.setVisible(true);
        }

        void makeWalls() {
            walls.clear();
            if (!mode.equals("WALLS")) return;
            int s = SIZE;
            walls.add(new Rectangle(0, 0, 4 * s, s));
            walls.add(new Rectangle(0, 0, s, 4 * s));
            walls.add(new Rectangle(13 * s, 0, 4 * s, s));
            walls.add(new Rectangle(16 * s, 0, s, 4 * s));
            walls.add(new Rectangle(6 * s, 4 * s, 5 * s, s));
            walls.add(new Rectangle(6 * s, 10 * s, 5 * s, s));
            walls.add(new Rectangle(0, 14 * s, 4 * s, s));
            walls.add(new Rectangle(0, 11 * s, s, 4 * s));
            walls.add(new Rectangle(13 * s, 14 * s, 4 * s, s));
            walls.add(new Rectangle(16 * s, 11 * s, s, 4 * s));
        }

        boolean blocked(int px, int py) {
            for (int i = 0; i<length; i++) {
                if (x[i] == px && y[i] == py) return true;
            }

            Rectangle r = new Rectangle(px, py, SIZE, SIZE);
            for (Rectangle wall : walls) {
                if (r.intersects(wall)) return true;
            }
            return false;
        }

        boolean foodTouchesSnake() {
            Rectangle food = new Rectangle(foodX - 10, foodY - 10, SIZE + 20, SIZE + 20);
            for (int i = 0; i<length; i++) {
                Rectangle part = new Rectangle(x[i], y[i], SIZE, SIZE);
                if (food.intersects(part)) return true;
            }
            return false;
        }

        void makeFood() {
            int oldX = foodX;
            int oldY = foodY;
            do {
                foodX = random.nextInt(W / SIZE) * SIZE;
                foodY = random.nextInt(H / SIZE) * SIZE;
            } while (blocked(foodX, foodY) || foodTouchesSnake() || (special && foodX == specialX && foodY == specialY)
                || (foodX == oldX && foodY == oldY));
        }

        void makeSpecial() {
            do {
                specialX = random.nextInt(W / SIZE) * SIZE;
                specialY = random.nextInt(H / SIZE) * SIZE;
            } while (blocked(specialX, specialY) || (specialX == foodX && specialY == foodY));
            special = true;
            specialTime = 7;
            SnakeGame.this.playSound(specialSound);
            makeFood();
            startSpecialTimer();
        }

        void startSpecialTimer() {
            if (!special || paused) return;
            if (specialTimer != null) specialTimer.stop();
            specialTimer = new javax.swing.Timer(1000, e -> {
                specialTime--;
                if (specialTime <= 0) {
                    special = false;
                    specialTimer.stop();
                }
                repaint();
            });
            specialTimer.start();
        }

        void move() {
            for (int i = length - 1; i> 0; i--) {
                x[i] = x[i - 1];
                y[i] = y[i - 1];
            }
            if (direction == 'U') y[0] -= SIZE;
            if (direction == 'D') y[0] += SIZE;
            if (direction == 'L') x[0] -= SIZE;
            if (direction == 'R') x[0] += SIZE;
            if (mode.equals("WRAP") || mode.equals("WALLS")) wrap();
        }

        void wrap() {
            if (x[0]<0) x[0] = W - SIZE;
            if (x[0] >= W) x[0] = 0;
            if (y[0]<0) y[0] = H - SIZE;
            if (y[0] >= H) y[0] = 0;
        }

        boolean specialHit() {
            int cx = specialX + 18;
            int cy = specialY + 18;
            double radius = 50;
            double left = x[0];
            double right = x[0] + SIZE;
            double top = y[0];
            double bottom = y[0] + SIZE;
            double nx = Math.max(left, Math.min(cx, right));
            double ny = Math.max(top, Math.min(cy, bottom));
            double dx = cx - nx;
            double dy = cy - ny;
            return dx * dx + dy * dy <= radius * radius;
        }

        void foodCheck() {
            if (new Rectangle(x[0], y[0], SIZE, SIZE).intersects(new Rectangle(foodX, foodY, SIZE, SIZE))) {
                SnakeGame.this.playSound(eatSound);
                length++;
                score++;
                if (score % 5 == 0) makeSpecial();
                else makeFood();
            }
            if (special && specialHit()) {
                SnakeGame.this.playSound(eatSound);
                score += 5;
                length++;
                special = false;
                if (specialTimer != null) specialTimer.stop();
            }
            updateScore();
        }

        void collision() {
            if (mode.equals("CLASSIC") && (x[0]<0 || x[0] >= W || y[0]<0 || y[0] >= H)) {
                die();
                return;
            }
            if (mode.equals("WALLS")) {
                Rectangle head = new Rectangle(x[0], y[0], SIZE, SIZE);
                for (Rectangle wall : walls) {
                    if (head.intersects(wall)) {
                        die();
                        return;
                    }
                }
            }
            for (int i = 1; i<length; i++) {
                if (x[0] == x[i] && y[0] == y[i]) {
                    die();
                    return;
                }
            }
        }

        void die() {
            running = false;
            stopTimers();
            SnakeGame.this.playSound(dieSound);
            saveScore();
            bottomPanel.setVisible(false);
            repaint();
        }

        void win() {
            running = false;
            won = true;
            stopTimers();
            saveScore();
            bottomPanel.setVisible(false);
            repaint();
        }

        void checkWin() {
            if (length >= (W / SIZE) * (H / SIZE)) win();
        }

        void stopTimers() {
            SnakeGame.this.stopBackgroundMusic();
            if (timer != null) timer.stop();
            if (specialTimer != null) specialTimer.stop();
        }

        void drawGame(Graphics g) {
            g.drawImage(background, 0, 0, W, H, this);
            if (mode.equals("WALLS")) {
                g.setColor(Color.BLACK);
                for (Rectangle wall : walls) g.fillRect(wall.x, wall.y, wall.width, wall.height);
            }
            if (foodX >= 0 && foodY >= 0) {
                g.drawImage(apple, foodX - 10, foodY - 10, SIZE + 20, SIZE + 20, this);
            }
            if (special) {
                g.setColor(specialTime % 2 == 0 ? new Color(150, 0, 200) : new Color(190, 60, 230));
                g.fillOval(specialX - 32, specialY - 32, 100, 100);
            }
            for (int i = 0; i<length; i++) {
                if (i == 0) drawSnakeHead(g, x[i], y[i]);
                else if (i == length - 1) drawSnakeTail(g, x[i], y[i]);
                else {
                    g.setColor(new Color(0, 160, 60));
                    g.fillRoundRect(x[i], y[i], SIZE, SIZE, 10, 10);
                }
            }
        }

        void drawSnakeHead(Graphics g, int px, int py) {
            Graphics2D g2 = (Graphics2D) g.create();
            double angle = 0;
            if (direction == 'D') angle = 0;
            if (direction == 'L') angle = Math.PI / 2;
            if (direction == 'U') angle = Math.PI;
            if (direction == 'R') angle = 3 * Math.PI / 2;
            g2.rotate(angle, px + SIZE / 2.0, py + SIZE / 2.0);
            g2.drawImage(snakeHead, px - 5, py - 5, SIZE + 10, SIZE + 10, this);
            g2.dispose();
        }

        void drawSnakeTail(Graphics g, int px, int py) {
            g.setColor(new Color(0, 160, 60));
            int[] tx = new int[3];
            int[] ty = new int[3];
            int bx = x[length - 2];
            int by = y[length - 2];
            if (px<bx) {
                tx[0] = px;
                ty[0] = py + SIZE / 2;
                tx[1] = px + SIZE;
                ty[1] = py;
                tx[2] = px + SIZE;
                ty[2] = py + SIZE;
            } else if (px> bx) {
                tx[0] = px + SIZE;
                ty[0] = py + SIZE / 2;
                tx[1] = px;
                ty[1] = py;
                tx[2] = px;
                ty[2] = py + SIZE;
            } else if (py<by) {
                tx[0] = px + SIZE / 2;
                ty[0] = py;
                tx[1] = px;
                ty[1] = py + SIZE;
                tx[2] = px + SIZE;
                ty[2] = py + SIZE;
            } else {
                tx[0] = px + SIZE / 2;
                ty[0] = py + SIZE;
                tx[1] = px;
                ty[1] = py;
                tx[2] = px + SIZE;
                ty[2] = py;
            }
            g.fillPolygon(tx, ty, 3);
        }

        void drawEnd(Graphics g) {
            g.setColor(new Color(0, 120, 50));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(won ? Color.WHITE : Color.RED);
            g.setFont(new Font("Georgia", Font.BOLD, 45));
            String title = won ? "YOU WON!" : "GAME OVER";
            FontMetrics f = g.getFontMetrics();
            g.drawString(title, (getWidth() - f.stringWidth(title)) / 2, 220);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Georgia", Font.BOLD, 25));
            String sc = "Score: " + score;
            f = g.getFontMetrics();
            g.drawString(sc, (getWidth() - f.stringWidth(sc)) / 2, 280);
            g.setFont(new Font("Georgia", Font.BOLD, 20));
            String replay = "Press R to Replay";
            String menu = "Press M for Menu";
            f = g.getFontMetrics();
            g.drawString(replay, (getWidth() - f.stringWidth(replay)) / 2, 330);
            g.drawString(menu, (getWidth() - f.stringWidth(menu)) / 2, 365);
        }

        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (running) drawGame(g);
            else drawEnd(g);
        }

        public void actionPerformed(ActionEvent e) {
            if (!running || paused) return;
            move();
            foodCheck();
            collision();
            checkWin();
            repaint();
        }

        public void keyPressed(KeyEvent e) {
            if (!running) {
                if (e.getKeyCode() == KeyEvent.VK_R) startGame();
                if (e.getKeyCode() == KeyEvent.VK_M) SnakeGame.this.showMenu();
                return;
            }
            if (e.getKeyCode() == KeyEvent.VK_UP && direction != 'D') direction = 'U';
            if (e.getKeyCode() == KeyEvent.VK_DOWN && direction != 'U') direction = 'D';
            if (e.getKeyCode() == KeyEvent.VK_LEFT && direction != 'R') direction = 'L';
            if (e.getKeyCode() == KeyEvent.VK_RIGHT && direction != 'L') direction = 'R';
            if (e.getKeyCode() == KeyEvent.VK_P) pauseGame();
        }

        public void keyTyped(KeyEvent e) {}

        public void keyReleased(KeyEvent e) {}
    }
}


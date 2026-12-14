package UI;

import core.GameStorage;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

public class ScoreboardMenu extends StackPane {
    public ScoreboardMenu(Runnable onBack) {
        setBackground(MainMenu.createMenuBackground());
        VBox content = new VBox(12);
        content.setAlignment(Pos.CENTER);
        content.setStyle("-fx-padding: 24px;");
        Label title = new Label("BẢNG XẾP HẠNG");
        title.setFont(Font.font(36));
        title.setStyle("-fx-font-weight: bold; -fx-text-fill: white;");
        content.getChildren().add(title);
        try {
            var scores = GameStorage.loadScores();
            if (scores.isEmpty()) {
                content.getChildren().add(scoreLine("Chưa có điểm nào được ghi nhận"));
            } else {
                content.getChildren().add(scoreLine("HẠNG  NGƯỜI CHƠI             ĐIỂM  THỜI GIAN  NGÀY"));
                int rank = 1;
                for (GameStorage.ScoreEntry entry : scores) {
                    content.getChildren().add(scoreLine(String.format("%2d.   %-20.20s %6d   %8s  %s", rank++, entry.name(),
                            entry.score(), GameStorage.formatDuration(entry.elapsedMillis()), entry.date())));
                }
            }
        } catch (Exception e) {
            content.getChildren().add(scoreLine("Không đọc được bảng điểm"));
        }
        content.getChildren().add(MainMenu.menuButton("Quay lại", onBack));
        getChildren().addAll(content, MainMenu.createBombermanDecoration());
    }

    private Label scoreLine(String text) {
        Label line = new Label(text);
        line.setStyle("-fx-font-family: monospace; -fx-font-size: 18px; -fx-text-fill: white; -fx-background-color: rgba(0,0,0,0.5); -fx-padding: 5px 8px;");
        return line;
    }
}

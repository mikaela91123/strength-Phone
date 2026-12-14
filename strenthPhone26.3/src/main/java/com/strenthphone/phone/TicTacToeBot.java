package com.strenthphone.phone;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class TicTacToeBot {
    public static final int EMPTY = 0;
    public static final int X = 1;
    public static final int O = 2;
    public static final int DRAW = 3;

    public static final int[][] WIN_LINES = {
            {0, 1, 2},
            {3, 4, 5},
            {6, 7, 8},
            {0, 3, 6},
            {1, 4, 7},
            {2, 5, 8},
            {0, 4, 8},
            {2, 4, 6}
    };

    private static final int[] CORNERS = {0, 2, 6, 8};
    private static final Random RNG = new Random();

    public enum Difficulty {
        EASY("Easy"),
        MEDIUM("Medium"),
        HARD("Hard");

        private final String label;

        Difficulty(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private TicTacToeBot() {
    }

    public static int opponentOf(int mark) {
        return mark == X ? O : X;
    }

    public static int checkWinner(int[] board) {
        if (board == null || board.length < 9) {
            return EMPTY;
        }
        for (int[] line : WIN_LINES) {
            int a = board[line[0]];
            if (a != EMPTY && a == board[line[1]] && a == board[line[2]]) {
                return a;
            }
        }
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY) {
                return EMPTY;
            }
        }
        return DRAW;
    }

    public static int[] findWinLine(int[] board) {
        if (board == null || board.length < 9) {
            return null;
        }
        for (int[] line : WIN_LINES) {
            int a = board[line[0]];
            if (a != EMPTY && a == board[line[1]] && a == board[line[2]]) {
                return new int[] {line[0], line[1], line[2]};
            }
        }
        return null;
    }

    public static int chooseMove(int[] board, int botMark, Difficulty difficulty) {
        return chooseMove(board, botMark, difficulty, RNG);
    }

    public static int chooseMove(int[] board, int botMark, Difficulty difficulty, Random rng) {
        if (board == null || board.length < 9) {
            return -1;
        }
        List<Integer> empty = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY) {
                empty.add(i);
            }
        }
        if (empty.isEmpty()) {
            return -1;
        }
        Random rand = rng != null ? rng : RNG;
        Difficulty diff = difficulty != null ? difficulty : Difficulty.MEDIUM;
        int humanMark = opponentOf(botMark);

        if (diff == Difficulty.EASY) {
            if (rand.nextFloat() < 0.20f) {
                int winMove = findImmediateWin(board, botMark);
                if (winMove >= 0) {
                    return winMove;
                }
            }
            return empty.get(rand.nextInt(empty.size()));
        }

        if (diff == Difficulty.MEDIUM) {
            int winMove = findImmediateWin(board, botMark);
            if (winMove >= 0) {
                return winMove;
            }
            int blockMove = findImmediateWin(board, humanMark);
            if (blockMove >= 0) {
                return blockMove;
            }
            if (rand.nextFloat() < 0.55f) {
                if (board[4] == EMPTY) {
                    return 4;
                }
                List<Integer> openCorners = new ArrayList<>(4);
                for (int c : CORNERS) {
                    if (board[c] == EMPTY) {
                        openCorners.add(c);
                    }
                }
                if (!openCorners.isEmpty()) {
                    return openCorners.get(rand.nextInt(openCorners.size()));
                }
            }
            return empty.get(rand.nextInt(empty.size()));
        }

        int[] copy = new int[9];
        System.arraycopy(board, 0, copy, 0, 9);
        int bestScore = Integer.MIN_VALUE;
        List<Integer> bestMoves = new ArrayList<>(9);
        for (int move : empty) {
            copy[move] = botMark;
            int score = minimax(copy, 1, false, botMark, humanMark, Integer.MIN_VALUE, Integer.MAX_VALUE);
            copy[move] = EMPTY;
            if (score > bestScore) {
                bestScore = score;
                bestMoves.clear();
                bestMoves.add(move);
            } else if (score == bestScore) {
                bestMoves.add(move);
            }
        }
        return bestMoves.get(rand.nextInt(bestMoves.size()));
    }

    private static int findImmediateWin(int[] board, int mark) {
        for (int[] line : WIN_LINES) {
            int count = 0;
            int emptyCell = -1;
            for (int idx : line) {
                if (board[idx] == mark) {
                    count++;
                } else if (board[idx] == EMPTY) {
                    emptyCell = idx;
                }
            }
            if (count == 2 && emptyCell >= 0) {
                return emptyCell;
            }
        }
        return -1;
    }

    private static int minimax(int[] board, int depth, boolean maximizing, int botMark, int humanMark, int alpha, int beta) {
        int result = checkWinner(board);
        if (result == botMark) {
            return 10 - depth;
        }
        if (result == humanMark) {
            return depth - 10;
        }
        if (result == DRAW) {
            return 0;
        }

        if (maximizing) {
            int best = Integer.MIN_VALUE;
            for (int i = 0; i < 9; i++) {
                if (board[i] != EMPTY) {
                    continue;
                }
                board[i] = botMark;
                int score = minimax(board, depth + 1, false, botMark, humanMark, alpha, beta);
                board[i] = EMPTY;
                if (score > best) {
                    best = score;
                }
                if (best > alpha) {
                    alpha = best;
                }
                if (beta <= alpha) {
                    break;
                }
            }
            return best;
        } else {
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < 9; i++) {
                if (board[i] != EMPTY) {
                    continue;
                }
                board[i] = humanMark;
                int score = minimax(board, depth + 1, true, botMark, humanMark, alpha, beta);
                board[i] = EMPTY;
                if (score < best) {
                    best = score;
                }
                if (best < beta) {
                    beta = best;
                }
                if (beta <= alpha) {
                    break;
                }
            }
            return best;
        }
    }
}

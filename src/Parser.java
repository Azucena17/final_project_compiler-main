import java.util.List;

public class Parser {
    private List<Token> tokens;
    private int pos;
    private ValidationResult result;

    public SelectStatement parse(List<Token> tokens, ValidationResult result) {
        this.tokens = tokens;
        this.pos = 0;
        this.result = result;
        SelectStatement statement = new SelectStatement();
        expect(TokenType.SELECT, "SYNTACTIC_EXPECTED_SELECT");
        parseColumns(statement);
        expect(TokenType.FROM, "SYNTACTIC_EXPECTED_FROM");
        Token table = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_TABLE");
        if (table != null) statement.table = table.lexeme;

        if (match(TokenType.WHERE)) {
            statement.where = new ConditionChain();
            if (parseWhereCondition(statement.where)) {
                while (matchConnector(statement.where)) {
                    if (!parseWhereCondition(statement.where)) break;
                }
            }
        }

        if (check(TokenType.SEMICOLON)) advance();
        if (!check(TokenType.EOF)) {
            result.diagnostics.add(new Diagnostic("SYNTACTIC_UNEXPECTED_TOKEN", "Token inesperado: " + current().lexeme, current().span));
        }
        return statement;
    }

    private void parseColumns(SelectStatement statement) {
        if (match(TokenType.STAR)) {
            statement.columns.add("*");
            return;
        }
        Token first = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
        if (first != null) statement.columns.add(first.lexeme);
        while (match(TokenType.COMMA)) {
            Token next = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_COLUMN");
            if (next != null) statement.columns.add(next.lexeme);
        }
    }

    private boolean parseWhereCondition(ConditionChain where) {
        Token column = expect(TokenType.IDENTIFIER, "SYNTACTIC_EXPECTED_WHERE_OPERAND");
        if (column == null) {
            skipUntilWhereBoundary();
            return false;
        }

        Token operator = parseWhereOperator();
        if (operator == null) {
            skipUntilWhereBoundary();
            return false;
        }

        Token literal = parseWhereLiteral();
        if (literal == null) {
            skipUntilWhereBoundary();
            return false;
        }

        where.conditions.add(new WhereCondition(
            column.lexeme,
            operator.lexeme,
            literal.lexeme,
            literalType(literal),
            column.span,
            operator.span,
            literal.span));
        return true;
    }

    private boolean matchConnector(ConditionChain where) {
        if (match(TokenType.AND)) {
            where.connectors.add("AND");
            return true;
        }
        if (match(TokenType.OR)) {
            where.connectors.add("OR");
            return true;
        }
        return false;
    }

    private Token parseWhereOperator() {
        if (isWhereOperator(current().type)) return advance();
        result.diagnostics.add(new Diagnostic(
            "SYNTACTIC_EXPECTED_WHERE_OPERATOR",
            "Se esperaba operador WHERE y se encontro " + current().type,
            current().span));
        return null;
    }

    private Token parseWhereLiteral() {
        if (isWhereLiteral(current().type)) return advance();
        result.diagnostics.add(new Diagnostic(
            "SYNTACTIC_EXPECTED_WHERE_OPERAND",
            "Se esperaba operando WHERE y se encontro " + current().type,
            current().span));
        return null;
    }

    private LiteralType literalType(Token token) {
        if (token.type == TokenType.NUMBER) return LiteralType.NUMBER;
        if (token.type == TokenType.STRING) return LiteralType.STRING;
        if (token.type == TokenType.TRUE || token.type == TokenType.FALSE) return LiteralType.BOOLEAN;
        return LiteralType.UNKNOWN;
    }

    private boolean isWhereOperator(TokenType type) {
        return type == TokenType.EQUAL
            || type == TokenType.GREATER
            || type == TokenType.LESS
            || type == TokenType.GREATER_EQUAL
            || type == TokenType.LESS_EQUAL
            || type == TokenType.NOT_EQUAL;
    }

    private boolean isWhereLiteral(TokenType type) {
        return type == TokenType.NUMBER
            || type == TokenType.STRING
            || type == TokenType.TRUE
            || type == TokenType.FALSE;
    }

    private void skipUntilWhereBoundary() {
        while (!check(TokenType.EOF) && !check(TokenType.SEMICOLON) && !check(TokenType.AND) && !check(TokenType.OR)) {
            advance();
        }
    }

    private Token expect(TokenType type, String code) {
        if (check(type)) return advance();
        result.diagnostics.add(new Diagnostic(code, "Se esperaba " + type + " y se encontró " + current().type, current().span));
        return null;
    }

    private boolean match(TokenType type) { if (check(type)) { advance(); return true; } return false; }
    private boolean check(TokenType type) { return current().type == type; }
    private Token current() { return tokens.get(pos); }
    private Token advance() { return tokens.get(pos++); }
}

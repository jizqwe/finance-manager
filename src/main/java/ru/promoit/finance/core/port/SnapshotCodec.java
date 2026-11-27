package ru.promoit.finance.core.port;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import ru.promoit.finance.core.model.WalletSnapshot;

public interface SnapshotCodec {

    String format();

    void write(WalletSnapshot snapshot, Writer writer) throws IOException;

    WalletSnapshot read(Reader reader) throws IOException;
}

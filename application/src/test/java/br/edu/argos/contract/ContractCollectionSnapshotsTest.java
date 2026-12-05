package br.edu.argos.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.argos.contract.common.CommonDtos;
import br.edu.argos.contract.connection.ConnectionDtos;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;

class ContractCollectionSnapshotsTest {

  @Test
  void paginatedResultsKeepTheirSnapshotAndNullElements() {
    var original = new ArrayList<String>();
    original.add("exemplo");
    original.add(null);
    var page = new CommonDtos.Page<>(original, 0, 50, 2, 1);

    original.clear();

    assertThat(page.items()).containsExactly("exemplo", null);
    assertThatThrownBy(() -> page.items().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void eventDataKeepsItsSnapshotAndNullValues() {
    var original = new LinkedHashMap<String, Object>();
    original.put("name", "exemplo.exe");
    original.put("optional", null);
    var event =
        new ConnectionDtos.ClientEvent(
            null, null, null, null, null, null, null, null, original, null, null, null);

    original.clear();

    assertThat(event.data()).containsEntry("name", "exemplo.exe").containsEntry("optional", null);
    assertThatThrownBy(() -> event.data().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}

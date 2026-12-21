// 나가는 어댑터: 등록된 DB 의 비밀번호를 로컬 파일에 둔다. Connect 는 같은 폴더를 /secrets 로 읽는다
@SecondaryAdapter
package com.brunosong.tablelink.database.secret;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;